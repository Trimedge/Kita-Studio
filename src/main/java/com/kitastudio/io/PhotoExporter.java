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
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/**
 * Saves the picture as PNG or JPG (chosen by the file name's ending). It hooks into the main view and
 * copies the pixels after the scene, its shadows and its effects are drawn, but before the interface
 * is drawn on top, so panels never end up in the photo. The picture can be cut to an aspect ratio.
 *
 * Add it to the main view after the post-processing, so it copies the finished picture.
 */
public class PhotoExporter implements SceneProcessor {

    /**
     * A request for the next frame: either a file to write, or (when {@code file} is null) someone who
     * wants the picture itself. Only touched on the engine thread.
     */
    private record Request(File file, float[] crop, Runnable onCaptured, Consumer<String> onDone,
                           Consumer<BufferedImage> onPicture) {
    }

    private ViewPort mainView;
    // Where the finished picture ends up: the screen (null) unless the view draws somewhere else.
    private FrameBuffer finishedPicture;
    private FrameBuffer screenTarget;
    private Renderer renderer;
    private Request pending;

    /**
     * Hooks the exporter into the main view; call after adding the post-processing, before the first frame.
     *
     * Once the picture effects are running, the view draws the bare scene into the effects' own buffer,
     * and only the effects' last step draws the finished picture to the view's real target. So the real
     * target is remembered here, before the effects take the view over, and the export reads from it.
     */
    public void attachTo(ViewPort mainView) {
        this.mainView = mainView;
        this.finishedPicture = mainView.getOutputFrameBuffer();
        this.screenTarget = finishedPicture;
        mainView.addProcessor(this);
    }

    /**
     * Asks for the next frame to be saved to {@code file}. Call on the engine thread.
     *
     * @param crop       part of the view to keep, {x, y, width, height} as shares of the view from 0 to 1
     *                   (y counted from the top); {0, 0, 1, 1} keeps everything
     * @param onCaptured runs on the engine thread as soon as the pixels are copied, before the file is written
     * @param onDone     receives a short message for the user; runs on a background thread
     */
    public void export(File file, float[] crop, Runnable onCaptured, Consumer<String> onDone) {
        pending = new Request(file, crop.clone(), onCaptured, onDone, null);
    }

    /**
     * Asks for the next frame as a picture, cut to {@code crop} (as in {@link #export}). {@code onPicture}
     * runs on the engine thread. Used for the small preview stored in scene files.
     */
    public void capture(float[] crop, Consumer<BufferedImage> onPicture) {
        pending = new Request(null, crop.clone(), () -> { }, message -> { }, onPicture);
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

        if (request.file() == null) {
            request.onPicture().accept(cropped(pixels, w, h, request.crop(), BufferedImage.TYPE_INT_RGB));
            return;
        }
        // Writing the file is slow, so do it on another thread to keep the studio responsive. It is not a
        // daemon thread, so closing the studio mid-export still lets the file finish instead of cutting it off.
        Thread writer = new Thread(() -> request.onDone().accept(write(pixels, w, h, request)), "PhotoExport");
        writer.setDaemon(false);
        writer.start();
    }

    private static String write(ByteBuffer pixels, int w, int h, Request request) {
        File file = request.file();
        boolean jpg = file.getName().toLowerCase().matches(".*\\.jpe?g");
        // JPG has no transparency, so it needs a plain red-green-blue picture.
        BufferedImage picture = cropped(pixels, w, h, request.crop(),
                jpg ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
        try {
            ImageIO.write(picture, jpg ? "jpg" : "png", file);
            return "Saved " + file.getName() + " (" + picture.getWidth() + " \u00D7 " + picture.getHeight() + ")";
        } catch (IOException e) {
            return "Could not save: " + e.getMessage();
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
        // Nothing to do before the frame.
    }

    @Override
    public void postQueue(RenderQueue queue) {
        // Nothing to do while the scene is queued.
    }

    @Override
    public void cleanup() {
        renderer = null;
    }

    @Override
    public void setProfiler(AppProfiler profiler) {
        // Not profiled.
    }
}
