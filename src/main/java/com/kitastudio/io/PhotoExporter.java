package com.kitastudio.io;

import com.jme3.post.SceneProcessor;
import com.jme3.profile.AppProfiler;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.Renderer;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import com.jme3.util.Screenshots;
import com.kitastudio.AppInfo;
import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.function.Consumer;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOInvalidTreeException;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import org.w3c.dom.Node;

/**
 * Saves the finished picture (PNG or JPG, with optional shot details) or copies it to the clipboard, reading
 * it before the interface is drawn; add after the post-processing.
 */
public class PhotoExporter implements SceneProcessor {

    private static final String PNG_TREE = "javax_imageio_png_1.0";
    private static final String JPG_TREE = "javax_imageio_jpeg_image_1.0";

    /** What happened to an export or copy: {@code done} is false on failure; {@code message} is for the user. */
    public record Outcome(boolean done, String message) {
    }

    /**
     * A request for the next frame. {@code use} receives the cut picture: on a background thread when
     * {@code background} is true, otherwise on the engine thread. Only touched on the engine thread.
     */
    private record Request(float[] crop, boolean opaque, Runnable onCaptured, Consumer<BufferedImage> use,
                           boolean background) {
    }

    private ViewPort mainView;
    // Where the finished picture ends up: the screen (null) unless the view draws somewhere else.
    private FrameBuffer finishedPicture;
    private FrameBuffer screenTarget;
    private Renderer renderer;
    // One request at a time: a new one replaces any that has not been captured yet.
    private Request pending;

    /** Call after adding the post-processing, before the first frame: it remembers the view's real target. */
    public void attachTo(ViewPort mainView) {
        this.mainView = mainView;
        this.finishedPicture = mainView.getOutputFrameBuffer();
        this.screenTarget = finishedPicture;
        mainView.addProcessor(this);
    }

    /**
     * Asks for the next frame to be saved to {@code file}. Call on the engine thread.
     *
     * @param details    shot details stored inside the file, or null for none
     * @param crop       part of the view to keep, {x, y, width, height} as shares of the view from 0 to 1
     *                   (y counted from the top); {0, 0, 1, 1} keeps everything
     * @param onCaptured runs on the engine thread as soon as the pixels are copied, before the file is written
     * @param onDone     receives the outcome; runs on a background thread
     */
    public void export(File file, ExportOptions options, String details, float[] crop, Runnable onCaptured,
                       Consumer<Outcome> onDone) {
        // JPG has no transparency, so it needs a plain red-green-blue picture.
        pending = new Request(crop.clone(), options.format() == PictureFormat.JPG, onCaptured,
                picture -> onDone.accept(write(picture, file, options, details)), true);
    }

    /** Asks for the next frame to be copied to the system clipboard; arguments as in {@link #export}. */
    public void copyToClipboard(float[] crop, Runnable onCaptured, Consumer<Outcome> onDone) {
        pending = new Request(crop.clone(), true, onCaptured, picture -> onDone.accept(copy(picture)), true);
    }

    /**
     * Asks for the next frame as a picture, cut to {@code crop} (as in {@link #export}). {@code onPicture}
     * runs on the engine thread. Used for the small preview stored in scene files.
     */
    public void capture(float[] crop, Consumer<BufferedImage> onPicture) {
        pending = new Request(crop.clone(), true, () -> { }, onPicture, false);
    }

    /**
     * For exports bigger than the view: makes the main view draw into an off-screen picture of
     * {@code width} x {@code height} pixels instead of the window, until {@link #renderToScreen} is called.
     * Call while the post-processing is taken out of the view (see PostProcessing.changeView).
     */
    public void renderOffScreen(int width, int height) {
        Texture2D colour = new Texture2D(width, height, Image.Format.RGBA8);
        // Marked as a screen-colour (sRGB) picture, so it ends up with the same colours as the window.
        colour.getImage().setColorSpace(ColorSpace.sRGB);
        FrameBuffer target = new FrameBuffer(width, height, 1);
        target.addColorTarget(FrameBuffer.FrameBufferTarget.newTarget(colour));
        target.setDepthTarget(FrameBuffer.FrameBufferTarget.newTarget(Image.Format.Depth));
        mainView.setOutputFrameBuffer(target);
        finishedPicture = target;
    }

    /** Makes the main view draw into the window again and frees the off-screen picture. */
    public void renderToScreen() {
        FrameBuffer offScreen = finishedPicture;
        mainView.setOutputFrameBuffer(screenTarget);
        finishedPicture = screenTarget;
        if (offScreen != null && offScreen != screenTarget) {
            offScreen.dispose();
        }
    }

    @Override
    public void initialize(RenderManager renderManager, ViewPort viewPort) {
        renderer = renderManager.getRenderer();
    }

    @Override
    public void reshape(ViewPort viewPort, int w, int h) {
        // Sizes are read from the camera at the moment of export, so nothing to remember here.
    }

    @Override
    public boolean isInitialized() {
        return renderer != null;
    }

    @Override
    public void postFrame(FrameBuffer sceneBuffer) {
        if (pending == null) {
            return;
        }
        Request request = pending;
        pending = null;

        // Reading pixels must happen here on the engine thread; it only runs once per export.
        // The engine reads the main view's own rectangle, which leaves out the docks and bars.
        Camera camera = mainView.getCamera();
        int w = Math.round((camera.getViewPortRight() - camera.getViewPortLeft()) * camera.getWidth());
        int h = Math.round((camera.getViewPortTop() - camera.getViewPortBottom()) * camera.getHeight());
        ByteBuffer pixels = BufferUtils.createByteBuffer(w * h * 4);
        // Ask for blue-green-red-alpha order, which is what the conversion below expects;
        // the default order swaps red and blue in the saved file.
        renderer.readFrameBufferWithFormat(finishedPicture, pixels, Image.Format.BGRA8);
        request.onCaptured().run();

        int type = request.opaque() ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB;
        if (!request.background()) {
            request.use().accept(cropped(pixels, w, h, request.crop(), type));
            return;
        }
        // Converting and writing are slow, so they run on another thread to keep the studio responsive. It is not
        // a daemon thread, so closing the studio mid-export still lets the file finish instead of cutting it off.
        Thread writer = new Thread(() -> request.use().accept(cropped(pixels, w, h, request.crop(), type)),
                "PhotoExport");
        writer.setDaemon(false);
        writer.start();
    }

    /** Writes {@code picture} to {@code file}; {@code details} (or null) is stored as text inside it. */
    static Outcome write(BufferedImage picture, File file, ExportOptions options, String details) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName(options.format().getExtension()).next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        if (options.format() == PictureFormat.JPG) {
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(options.jpgQuality());
        }
        IIOMetadata metadata = details == null ? null : metadata(writer, picture, param, options.format(), details);
        // Through a stream that replaces the file: ImageIO's own file stream leaves old bytes past the new end.
        try (OutputStream out = Files.newOutputStream(file.toPath());
             ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(picture, null, metadata), param);
        } catch (IOException e) {
            return new Outcome(false, "Could not save " + file.getName() + ": " + e.getMessage());
        } finally {
            writer.dispose();
        }
        String saved = "Saved " + file.getName() + " (" + picture.getWidth() + " \u00D7 " + picture.getHeight() + ")";
        return new Outcome(true, details != null && metadata == null ? saved + ", without shot details" : saved);
    }

    // PNG keeps the details as text chunks, JPG as a comment; plain ImageIO cannot write EXIF.
    // Returns null when the writer refuses the details, so the picture is still saved.
    private static IIOMetadata metadata(ImageWriter writer, BufferedImage picture, ImageWriteParam param,
                                        PictureFormat format, String details) {
        IIOMetadata metadata = writer.getDefaultImageMetadata(
                ImageTypeSpecifier.createFromRenderedImage(picture), param);
        String software = AppInfo.NAME + " " + AppInfo.VERSION;
        try {
            if (format == PictureFormat.PNG) {
                IIOMetadataNode text = new IIOMetadataNode("tEXt");
                text.appendChild(textEntry("Software", software));
                text.appendChild(textEntry("Description", details));
                IIOMetadataNode root = new IIOMetadataNode(PNG_TREE);
                root.appendChild(text);
                metadata.mergeTree(PNG_TREE, root);
            } else {
                Node root = metadata.getAsTree(JPG_TREE);
                Node markers = child(root, "markerSequence");
                IIOMetadataNode comment = new IIOMetadataNode("com");
                comment.setAttribute("comment", software + "\n" + details);
                // Before the frame and scan markers, where a JPG comment belongs.
                markers.insertBefore(comment, markers.getFirstChild());
                metadata.setFromTree(JPG_TREE, root);
            }
            return metadata;
        } catch (IIOInvalidTreeException e) {
            return null;
        }
    }

    private static IIOMetadataNode textEntry(String keyword, String value) {
        IIOMetadataNode entry = new IIOMetadataNode("tEXtEntry");
        entry.setAttribute("keyword", keyword);
        entry.setAttribute("value", value);
        return entry;
    }

    private static Node child(Node parent, String name) throws IIOInvalidTreeException {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (name.equals(node.getNodeName())) {
                return node;
            }
        }
        throw new IIOInvalidTreeException("No " + name + " in the metadata", parent);
    }

    private static Outcome copy(BufferedImage picture) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new PictureSelection(picture), null);
            return new Outcome(true, "Copied the picture (" + picture.getWidth() + " \u00D7 "
                    + picture.getHeight() + ")");
        } catch (IllegalStateException | HeadlessException e) {
            return new Outcome(false, "Could not copy: " + e.getMessage());
        }
    }

    /** A picture on the clipboard, offered as an image only. */
    private record PictureSelection(BufferedImage picture) implements Transferable {

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[] {DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return picture;
        }
    }

    // Turns the copied pixels into a picture and cuts it to the crop.
    private static BufferedImage cropped(ByteBuffer pixels, int w, int h, float[] crop, int type) {
        BufferedImage view = new BufferedImage(w, h, BufferedImage.TYPE_4BYTE_ABGR);
        // Also flips the rows, because the engine stores them bottom to top.
        Screenshots.convertScreenShot(pixels, view);
        int x = Math.round(crop[0] * w);
        int y = Math.round(crop[1] * h);
        int cropWidth = Math.max(1, Math.min(w - x, Math.round(crop[2] * w)));
        int cropHeight = Math.max(1, Math.min(h - y, Math.round(crop[3] * h)));
        BufferedImage picture = new BufferedImage(cropWidth, cropHeight, type);
        picture.getGraphics().drawImage(view.getSubimage(x, y, cropWidth, cropHeight), 0, 0, null);
        return picture;
    }

    @Override
    public void preFrame(float tpf) {
    }

    @Override
    public void postQueue(RenderQueue queue) {
    }

    @Override
    public void cleanup() {
        renderer = null;
    }

    @Override
    public void setProfiler(AppProfiler profiler) {
    }
}
