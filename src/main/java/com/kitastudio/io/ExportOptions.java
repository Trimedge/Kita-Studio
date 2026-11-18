package com.kitastudio.io;

/** How a picture file is written: its format and, for JPG, the quality from 0 to 1. */
public record ExportOptions(PictureFormat format, float jpgQuality) {
}
