package com.kitastudio.camera;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture3D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;

/** A 3D colour look-up table from a file, as a texture the effect shader can read; shareable by many layers. */
public final class LookUpTable {

    private final String name;
    private final File file;
    private final int size;
    private final Vector3f domainMin;
    private final Vector3f domainMax;
    private final Texture3D texture;

    /** {@code values}: size³ RGB triples, red changing fastest (the .cube order). */
    public LookUpTable(String name, File file, int size, float[] domainMin, float[] domainMax, float[] values) {
        if (values.length != size * size * size * 3) {
            throw new IllegalArgumentException("Expected " + size + "\u00B3 colours, got " + values.length / 3);
        }
        this.name = name;
        this.file = file;
        this.size = size;
        this.domainMin = new Vector3f(domainMin[0], domainMin[1], domainMin[2]);
        this.domainMax = new Vector3f(domainMax[0], domainMax[1], domainMax[2]);
        // Half floats: enough precision against 8-bit banding, half the memory of full floats.
        ByteBuffer data = BufferUtils.createByteBuffer(values.length * 2);
        for (float value : values) {
            data.putShort(FastMath.convertFloatToHalf(value));
        }
        data.flip();
        ArrayList<ByteBuffer> slices = new ArrayList<>();
        slices.add(data);
        texture = new Texture3D(new Image(Image.Format.RGB16F, size, size, size, slices, ColorSpace.Linear));
        texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
        texture.setWrap(Texture.WrapMode.EdgeClamp);
    }

    public String getName() {
        return name;
    }

    /** Where it was read from; scene files and saved looks keep a copy. */
    public File getFile() {
        return file;
    }

    public int getSize() {
        return size;
    }

    Vector3f getDomainMin() {
        return domainMin;
    }

    Vector3f getDomainMax() {
        return domainMax;
    }

    Texture3D getTexture() {
        return texture;
    }
}
