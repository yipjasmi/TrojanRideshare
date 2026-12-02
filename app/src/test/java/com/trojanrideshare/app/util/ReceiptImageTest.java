package com.trojanrideshare.app.util;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** White-box tests for how a receipt photo is sized before it is stored. */
public class ReceiptImageTest {
    @Test
    public void targetSize_keepsAPhotoThatAlreadyFits() {
        assertArrayEquals(new int[] {1280, 960}, ReceiptImage.targetSize(1280, 960));
        assertArrayEquals(new int[] {300, 500}, ReceiptImage.targetSize(300, 500));
    }

    @Test
    public void targetSize_scalesTheLongEdgeDownToTheLimitKeepingTheShape() {
        assertArrayEquals(new int[] {1280, 960}, ReceiptImage.targetSize(4032, 3024));
        assertArrayEquals(new int[] {960, 1280}, ReceiptImage.targetSize(3024, 4032));
    }

    @Test
    public void targetSize_neverReturnsAZeroSide() {
        assertArrayEquals(new int[] {1280, 1}, ReceiptImage.targetSize(100_000, 10));
        assertArrayEquals(new int[] {1, 1}, ReceiptImage.targetSize(0, 0));
    }

    @Test
    public void sampleSize_halvesOnlyWhileTheLongEdgeStaysAtOrAboveTheLimit() {
        assertEquals(1, ReceiptImage.sampleSize(1280, 720));
        assertEquals(1, ReceiptImage.sampleSize(2559, 1000));
        assertEquals(2, ReceiptImage.sampleSize(2560, 1440));
        assertEquals(2, ReceiptImage.sampleSize(4032, 3024));
        assertEquals(4, ReceiptImage.sampleSize(5120, 3840));
    }
}
