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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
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

/** Saves or copies the finished picture, read before the interface is drawn; add after post-processing. */
public class PhotoExporter implements SceneProcessor {

    private static final Logger LOG = Logger.getLogger(PhotoExporter.class.getName());

    private static final String PNG_TREE = "javax_imageio_png_1.0";
    private static final String JPG_TREE = "javax_imageio_jpeg_image_1.0";

    public record Outcome(boolean done, String message) {
    }

    /** {@code use} runs on a background thread if {@code background}, else the engine thread. Engine thread only. */
    private record Request(float[] crop, boolean opaque, Runnable onCaptured, Consumer<BufferedImage> use,
                           boolean background) {
    }

    private ViewPort mainView;
    // Null means the screen.
    private FrameBuffer finishedPicture;
    private FrameBuffer screenTarget;
    private Renderer renderer;
    private Request pending;

    /** Call after adding the post-processing, before the first frame. */
    public void attachTo(ViewPort mainView) {
        this.mainView = mainView;
        this.finishedPicture = mainView.getOutputFrameBuffer();
        this.screenTarget = finishedPicture;
        mainView.addProcessor(this);
    }

    /** Engine thread. {@code crop} is {x, y, w, h} as 0-1 shares, y from the top; {@code onDone} runs off-thread. */
    public void export(File file, ExportOptions options, PictureDetails details, float[] crop, Runnable onCaptured,
                       Consumer<Outcome> onDone) {
        // JPG has no transparency.
        pending = new Request(crop.clone(), options.format() == PictureFormat.JPG, onCaptured,
                picture -> onDone.accept(write(picture, file, options, details)), true);
    }

    /** Like {@link #export}, then also copies the picture to the clipboard. Engine thread. */
    public void exportAndCopy(File file, ExportOptions options, PictureDetails details, float[] crop,
                              Runnable onCaptured, Consumer<Outcome> onDone) {
        // Not opaque, so the PNG keeps its transparency like a plain export.
        pending = new Request(crop.clone(), false, onCaptured,
                picture -> onDone.accept(saveAndCopy(picture, file, options, details)), true);
    }

    /** Any thread. Does not copy when the save failed. */
    public static Outcome saveAndCopy(BufferedImage picture, File file, ExportOptions options,
                                      PictureDetails details) {
        Outcome saved = write(picture, file, options, details);
        if (!saved.done()) {
            return saved;
        }
        // The clipboard gets the opaque picture, as in copyToClipboard.
        BufferedImage opaque = new BufferedImage(picture.getWidth(), picture.getHeight(), BufferedImage.TYPE_INT_RGB);
        opaque.getGraphics().drawImage(picture, 0, 0, null);
        Outcome copied = copy(opaque);
        return new Outcome(true, saved.message()
                + (copied.done() ? " and copied to the clipboard" : " (" + copied.message() + ")"));
    }

    public void copyToClipboard(float[] crop, Runnable onCaptured, Consumer<Outcome> onDone) {
        pending = new Request(crop.clone(), true, onCaptured, picture -> onDone.accept(copy(picture)), true);
    }

    /** {@code onPicture} runs on the engine thread. */
    public void capture(float[] crop, Consumer<BufferedImage> onPicture) {
        pending = new Request(crop.clone(), true, () -> { }, onPicture, false);
    }

    /** Call while the post-processing is taken out of the view (see PostProcessing.changeView). */
    public void renderOffScreen(int width, int height) {
        Texture2D colour = new Texture2D(width, height, Image.Format.RGBA8);
        // sRGB so it matches the window's colours.
        colour.getImage().setColorSpace(ColorSpace.sRGB);
        FrameBuffer target = new FrameBuffer(width, height, 1);
        target.addColorTarget(FrameBuffer.FrameBufferTarget.newTarget(colour));
        target.setDepthTarget(FrameBuffer.FrameBufferTarget.newTarget(Image.Format.Depth));
        mainView.setOutputFrameBuffer(target);
        finishedPicture = target;
    }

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

        // Engine thread only; the main view's rectangle leaves out the docks and bars.
        Camera camera = mainView.getCamera();
        int w = Math.round((camera.getViewPortRight() - camera.getViewPortLeft()) * camera.getWidth());
        int h = Math.round((camera.getViewPortTop() - camera.getViewPortBottom()) * camera.getHeight());
        ByteBuffer pixels = BufferUtils.createByteBuffer(w * h * 4);
        // The default order swaps red and blue in the saved file.
        renderer.readFrameBufferWithFormat(finishedPicture, pixels, Image.Format.BGRA8);
        request.onCaptured().run();

        int type = request.opaque() ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB;
        if (!request.background()) {
            request.use().accept(cropped(pixels, w, h, request.crop(), type));
            return;
        }
        // Not a daemon, so closing the studio mid-export still finishes the file.
        Thread writer = new Thread(() -> request.use().accept(cropped(pixels, w, h, request.crop(), type)),
                "PhotoExport");
        writer.setDaemon(false);
        writer.start();
    }

    /** Any thread; {@code details} may be null. */
    public static Outcome write(BufferedImage picture, File file, ExportOptions options, PictureDetails details) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName(options.format().getExtension()).next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        if (options.format() == PictureFormat.JPG) {
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(options.jpgQuality());
        }
        IIOMetadata metadata = details == null ? null : metadata(writer, picture, param, options.format(), details);
        // ImageIO's own file stream leaves old bytes past the new end.
        try (OutputStream out = Files.newOutputStream(file.toPath());
             ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(picture, null, metadata), param);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not save " + file, e);
            return new Outcome(false, "Could not save " + file.getName() + ": " + e.getMessage());
        } finally {
            writer.dispose();
        }
        String saved = "Saved " + file.getName() + " (" + picture.getWidth() + " \u00D7 " + picture.getHeight() + ")";
        return new Outcome(true, details != null && metadata == null ? saved + ", without details" : saved);
    }

    // Plain ImageIO cannot write EXIF. Null when the writer refuses the details, so the picture is still saved.
    private static IIOMetadata metadata(ImageWriter writer, BufferedImage picture, ImageWriteParam param,
                                        PictureFormat format, PictureDetails details) {
        IIOMetadata metadata = writer.getDefaultImageMetadata(
                ImageTypeSpecifier.createFromRenderedImage(picture), param);
        String software = AppInfo.NAME + " " + AppInfo.VERSION;
        try {
            if (format == PictureFormat.PNG) {
                IIOMetadataNode root = new IIOMetadataNode(PNG_TREE);
                IIOMetadataNode text = new IIOMetadataNode("tEXt");
                text.appendChild(textEntry("Software", software));
                if (!isBlank(details.shot())) {
                    text.appendChild(textEntry("Comment", details.shot()));
                }
                root.appendChild(text);
                // iTXt is UTF-8, so names and titles in any language survive; tEXt is Latin-1 only.
                IIOMetadataNode international = new IIOMetadataNode("iTXt");
                addInternational(international, "Title", details.title());
                addInternational(international, "Author", details.author());
                addInternational(international, "Copyright", details.copyright());
                addInternational(international, "Description", details.description());
                if (international.hasChildNodes()) {
                    root.appendChild(international);
                }
                metadata.mergeTree(PNG_TREE, root);
            } else {
                Node root = metadata.getAsTree(JPG_TREE);
                Node markers = child(root, "markerSequence");
                IIOMetadataNode comment = new IIOMetadataNode("com");
                // UTF-8 bytes: the plain "comment" attribute would be cut down to Latin-1.
                comment.setUserObject(jpgComment(software, details).getBytes(StandardCharsets.UTF_8));
                // Before the frame and scan markers, where a JPG comment belongs.
                markers.insertBefore(comment, markers.getFirstChild());
                metadata.setFromTree(JPG_TREE, root);
            }
            return metadata;
        } catch (IIOInvalidTreeException e) {
            return null;
        }
    }

    /** JPG has one comment, so everything goes in it: the scene's details, then the software and shot settings. */
    private static String jpgComment(String software, PictureDetails details) {
        StringBuilder text = new StringBuilder();
        appendLine(text, "Title: ", details.title());
        appendLine(text, "Photographer: ", details.author());
        appendLine(text, "Copyright: ", details.copyright());
        if (!isBlank(details.description())) {
            text.append(details.description().strip()).append('\n');
        }
        if (!text.isEmpty()) {
            text.append('\n');
        }
        text.append(software);
        if (!isBlank(details.shot())) {
            text.append('\n').append(details.shot());
        }
        return text.toString();
    }

    private static void appendLine(StringBuilder text, String name, String value) {
        if (!isBlank(value)) {
            text.append(name).append(value.strip()).append('\n');
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static void addInternational(IIOMetadataNode parent, String keyword, String value) {
        if (isBlank(value)) {
            return;
        }
        IIOMetadataNode entry = new IIOMetadataNode("iTXtEntry");
        entry.setAttribute("keyword", keyword);
        entry.setAttribute("compressionFlag", "FALSE");
        entry.setAttribute("compressionMethod", "0");
        entry.setAttribute("languageTag", "");
        entry.setAttribute("translatedKeyword", "");
        entry.setAttribute("text", value.strip());
        parent.appendChild(entry);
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
            LOG.log(Level.WARNING, "Could not copy the picture", e);
            return new Outcome(false, "Could not copy: " + e.getMessage());
        }
    }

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

    private static BufferedImage cropped(ByteBuffer pixels, int w, int h, float[] crop, int type) {
        BufferedImage view = new BufferedImage(w, h, BufferedImage.TYPE_4BYTE_ABGR);
        // Also flips rows (engine stores them bottom to top).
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
