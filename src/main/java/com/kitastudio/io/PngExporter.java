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
import com.jme3.util.BufferUtils;
import com.jme3.util.Screenshots;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/**
 * Saves the picture as a PNG. It hooks into the main view and copies the pixels right after
 * the scene is drawn and before the interface is drawn on top, so panels never end up in the photo.
 */
public class PngExporter implements SceneProcessor {

    private ViewPort mainView;
    private Renderer renderer;
    private int width;
    private int height;
    // Set by export(), handled at the end of the next frame. Only touched on the engine thread.
    private File pendingFile;
    private Consumer<String> pendingCallback;

    /** Hooks the exporter into the main view. */
    public void attachTo(ViewPort mainView) {
        this.mainView = mainView;
        mainView.addProcessor(this);
    }

    /**
     * Asks for the next frame to be saved to {@code file}. Call on the engine thread.
     * {@code onDone} receives a short message for the user and runs on a background thread.
     */
    public void export(File file, Consumer<String> onDone) {
        pendingFile = file;
        pendingCallback = onDone;
        // Shadows are drawn by processors in the same list. Lights added after startup sit behind us,
        // so move to the end of the list to copy the picture after every shadow is drawn.
        mainView.removeProcessor(this);
        mainView.addProcessor(this);
    }

    @Override
    public void initialize(RenderManager renderManager, ViewPort viewPort) {
        renderer = renderManager.getRenderer();
        reshape(viewPort, viewPort.getCamera().getWidth(), viewPort.getCamera().getHeight());
    }

    @Override
    public void reshape(ViewPort viewPort, int w, int h) {
        width = w;
        height = h;
    }

    @Override
    public boolean isInitialized() {
        return renderer != null;
    }

    @Override
    public void postFrame(FrameBuffer out) {
        if (pendingFile == null) {
            return;
        }
        File file = pendingFile;
        Consumer<String> onDone = pendingCallback;
        pendingFile = null;
        pendingCallback = null;

        // Reading pixels must happen here on the engine thread; it only runs once per export.
        // The engine reads the main view's own rectangle, which leaves out the sidebar.
        Camera camera = mainView.getCamera();
        int w = Math.round((camera.getViewPortRight() - camera.getViewPortLeft()) * width);
        int h = Math.round((camera.getViewPortTop() - camera.getViewPortBottom()) * height);
        ByteBuffer pixels = BufferUtils.createByteBuffer(w * h * 4);
        // Ask for blue-green-red-alpha order, which is what the conversion below expects;
        // the default order swaps red and blue in the saved file.
        renderer.readFrameBufferWithFormat(out, pixels, Image.Format.BGRA8);

        // Writing the file is slow, so do it on another thread to keep the studio responsive.
        Thread writer = new Thread(() -> onDone.accept(writePng(pixels, w, h, file)), "PngExport");
        writer.setDaemon(true);
        writer.start();
    }

    private static String writePng(ByteBuffer pixels, int w, int h, File file) {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_4BYTE_ABGR);
        // Also flips the rows, because the engine stores them bottom to top.
        Screenshots.convertScreenShot(pixels, image);
        try {
            ImageIO.write(image, "png", file);
            return "Saved " + file.getName();
        } catch (IOException e) {
            return "Could not save: " + e.getMessage();
        }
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
