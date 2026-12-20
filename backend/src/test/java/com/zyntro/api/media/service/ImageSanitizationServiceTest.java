package com.zyntro.api.media.service;

import com.zyntro.api.common.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageSanitizationServiceTest {

    private static final long MAX_BYTES = 5_242_880L;
    private static final Set<String> ALLOWED = Set.of("image/jpeg", "image/png", "image/webp", "image/avif");

    private ImageSanitizationService service;

    @BeforeEach
    void setUp() {
        service = new ImageSanitizationService();
    }

    @Test
    void sanitizesJpegAndStripsEmbeddedExifApp1Segment() throws Exception {
        byte[] cleanJpeg = createTestImageBytes("jpeg", 64, 48);
        byte[] exifPayload = "Exif\0\0FAKE-GPS-30.0444-31.2357".getBytes(StandardCharsets.US_ASCII);
        byte[] withExif = new byte[cleanJpeg.length + 4 + exifPayload.length];
        // Insert APP1 (0xFF 0xE1) segment immediately after SOI (0xFF 0xD8).
        withExif[0] = cleanJpeg[0];
        withExif[1] = cleanJpeg[1];
        withExif[2] = (byte) 0xFF;
        withExif[3] = (byte) 0xE1;
        int segLen = exifPayload.length + 2;
        withExif[4] = (byte) ((segLen >> 8) & 0xFF);
        withExif[5] = (byte) (segLen & 0xFF);
        System.arraycopy(exifPayload, 0, withExif, 6, exifPayload.length);
        System.arraycopy(cleanJpeg, 2, withExif, 6 + exifPayload.length, cleanJpeg.length - 2);

        String rawAsAscii = new String(withExif, StandardCharsets.ISO_8859_1);
        assertTrue(rawAsAscii.contains("FAKE-GPS"));

        ImageSanitizationService.SanitizedImage result = service.sanitize(withExif, MAX_BYTES, ALLOWED);
        assertEquals("image/jpeg", result.contentType());
        assertEquals(64, result.width());
        assertEquals(48, result.height());
        assertTrue(result.exifStripped());
        assertFalse(new String(result.bytes(), StandardCharsets.ISO_8859_1).contains("FAKE-GPS"));
    }

    @Test
    void sanitizesPngCleanly() throws Exception {
        byte[] png = createTestImageBytes("png", 32, 32);
        ImageSanitizationService.SanitizedImage result = service.sanitize(png, MAX_BYTES, ALLOWED);
        assertEquals("image/png", result.contentType());
        assertEquals(32, result.width());
        assertEquals(32, result.height());
        assertTrue(result.exifStripped());
    }

    @Test
    void stripsExifAndXmpChunksFromWebp() {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        // VP8X chunk (10 bytes): flags byte has EXIF (0x08) and XMP (0x04) set, width=100 (99), height=50 (49)
        byte[] vp8x = new byte[]{0x0C, 0, 0, 0, 99, 0, 0, 49, 0, 0};
        writeChunk(body, "VP8X", vp8x);
        writeChunk(body, "EXIF", "GPS-DATA".getBytes(StandardCharsets.US_ASCII));
        writeChunk(body, "XMP ", "<xmp/>".getBytes(StandardCharsets.US_ASCII));
        byte[] webp = wrapRiffWebp(body.toByteArray());

        ImageSanitizationService.SanitizedImage result = service.sanitize(webp, MAX_BYTES, ALLOWED);
        assertEquals("image/webp", result.contentType());
        assertEquals(100, result.width());
        assertEquals(50, result.height());
        String outStr = new String(result.bytes(), StandardCharsets.ISO_8859_1);
        assertFalse(outStr.contains("GPS-DATA"));
        assertFalse(outStr.contains("<xmp/>"));
        // VP8X flags cleared EXIF and XMP bits
        assertEquals(0, result.bytes()[20] & 0x0C);
    }

    @Test
    void acceptsValidAvifAndRejectsMp4DisguisedAsAvif() {
        byte[] mp4 = buildFtypBox("isom", "isommp42");
        assertFalse(service.matchesDeclaredMagicBytes("image/avif", mp4));
        assertEquals("INVALID_MEDIA_TYPE", assertThrows(
                AppException.class,
                () -> service.sanitize(mp4, MAX_BYTES, ALLOWED)
        ).getErrorCode());

        byte[] avif = buildSyntheticAvif(200, 150, true);
        assertTrue(service.matchesDeclaredMagicBytes("image/avif", avif));
        ImageSanitizationService.SanitizedImage result = service.sanitize(avif, MAX_BYTES, ALLOWED);
        assertEquals("image/avif", result.contentType());
        assertEquals(200, result.width());
        assertEquals(150, result.height());
        // File length is preserved (Exif box replaced in-place with zeroed 'free' box so iloc offsets stay intact).
        assertEquals(avif.length, result.bytes().length);
        String avifOut = new String(result.bytes(), StandardCharsets.ISO_8859_1);
        assertFalse(avifOut.contains("SECRET-GPS"));
        assertTrue(avifOut.contains("free"));

        byte[] avifWithEmbeddedExif = buildSyntheticAvifWithEmbeddedExifItem(200, 150);
        assertEquals("MEDIA_METADATA_UNSUPPORTED", assertThrows(
                AppException.class,
                () -> service.sanitize(avifWithEmbeddedExif, MAX_BYTES, ALLOWED)
        ).getErrorCode());
    }

    @Test
    void rejectsExeSvgOversizedAndDecompressionBombHeaders() {
        byte[] exe = "MZ\0\0\0\0\0\0\0\0\0\0".getBytes(StandardCharsets.ISO_8859_1);
        assertEquals("INVALID_MEDIA_TYPE", assertThrows(
                AppException.class, () -> service.sanitize(exe, MAX_BYTES, ALLOWED)
        ).getErrorCode());

        byte[] svg = "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8);
        assertEquals("INVALID_MEDIA_TYPE", assertThrows(
                AppException.class, () -> service.sanitize(svg, MAX_BYTES, ALLOWED)
        ).getErrorCode());

        byte[] tinyOver = new byte[16];
        assertEquals("MEDIA_TOO_LARGE", assertThrows(
                AppException.class, () -> service.sanitize(tinyOver, 8, ALLOWED)
        ).getErrorCode());

        // Minimal PNG signature + IHDR declaring 4500x4500 pixels (exceeds 4096 / 16 MP guard)
        byte[] bombPng = new byte[]{
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A,
                0, 0, 0, 13, 'I', 'H', 'D', 'R',
                0, 0, 0x11, (byte) 0x94, // width 4500
                0, 0, 0x11, (byte) 0x94, // height 4500
                8, 2, 0, 0, 0,
                0, 0, 0, 0
        };
        AppException ex = assertThrows(AppException.class, () -> service.sanitize(bombPng, MAX_BYTES, ALLOWED));
        assertNotEquals("INVALID_MEDIA_TYPE", ex.getErrorCode());
        assertEquals("MEDIA_DIMENSIONS_EXCEEDED", ex.getErrorCode());
    }

    private byte[] createTestImageBytes(String format, int width, int height) throws Exception {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0, 90, 200));
        g.fillRect(0, 0, width, height);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(img, format, baos));
        return baos.toByteArray();
    }

    private void writeChunk(ByteArrayOutputStream out, String fourCc, byte[] data) {
        out.writeBytes(fourCc.getBytes(StandardCharsets.US_ASCII));
        int len = data.length;
        out.write(len & 0xFF);
        out.write((len >> 8) & 0xFF);
        out.write((len >> 16) & 0xFF);
        out.write((len >> 24) & 0xFF);
        out.writeBytes(data);
        if ((len & 1) == 1) {
            out.write(0);
        }
    }

    private byte[] wrapRiffWebp(byte[] body) {
        byte[] result = new byte[12 + body.length];
        result[0] = 'R'; result[1] = 'I'; result[2] = 'F'; result[3] = 'F';
        int total = 4 + body.length;
        result[4] = (byte) (total & 0xFF);
        result[5] = (byte) ((total >> 8) & 0xFF);
        result[6] = (byte) ((total >> 16) & 0xFF);
        result[7] = (byte) ((total >> 24) & 0xFF);
        result[8] = 'W'; result[9] = 'E'; result[10] = 'B'; result[11] = 'P';
        System.arraycopy(body, 0, result, 12, body.length);
        return result;
    }

    private byte[] buildFtypBox(String major, String compatible) {
        byte[] compatBytes = compatible.getBytes(StandardCharsets.US_ASCII);
        int size = 16 + compatBytes.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream(size);
        writeU32BE(out, size);
        out.writeBytes("ftyp".getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(major.getBytes(StandardCharsets.US_ASCII));
        writeU32BE(out, 0);
        out.writeBytes(compatBytes);
        return out.toByteArray();
    }

    private byte[] buildSyntheticAvif(int width, int height, boolean includeExif) {
        ByteArrayOutputStream ispe = new ByteArrayOutputStream();
        writeU32BE(ispe, 20);
        ispe.writeBytes("ispe".getBytes(StandardCharsets.US_ASCII));
        writeU32BE(ispe, 0);
        writeU32BE(ispe, width);
        writeU32BE(ispe, height);

        ByteArrayOutputStream ipco = wrapBox("ipco", ispe.toByteArray());
        ByteArrayOutputStream iprp = wrapBox("iprp", ipco.toByteArray());
        ByteArrayOutputStream metaPayload = new ByteArrayOutputStream();
        writeU32BE(metaPayload, 0); // version/flags
        metaPayload.writeBytes(iprp.toByteArray());
        ByteArrayOutputStream meta = wrapBox("meta", metaPayload.toByteArray());

        ByteArrayOutputStream full = new ByteArrayOutputStream();
        full.writeBytes(buildFtypBox("avif", "mif1avif"));
        full.writeBytes(meta.toByteArray());
        if (includeExif) {
            full.writeBytes(wrapBox("Exif", "SECRET-GPS".getBytes(StandardCharsets.US_ASCII)).toByteArray());
        }
        return full.toByteArray();
    }

    private byte[] buildSyntheticAvifWithEmbeddedExifItem(int width, int height) {
        ByteArrayOutputStream ispe = new ByteArrayOutputStream();
        writeU32BE(ispe, 20);
        ispe.writeBytes("ispe".getBytes(StandardCharsets.US_ASCII));
        writeU32BE(ispe, 0);
        writeU32BE(ispe, width);
        writeU32BE(ispe, height);

        ByteArrayOutputStream infePayload = new ByteArrayOutputStream();
        infePayload.write(2); // version 2
        infePayload.write(0); infePayload.write(0); infePayload.write(0); // flags
        infePayload.write(0); infePayload.write(1); // item_ID = 1
        infePayload.write(0); infePayload.write(0); // item_protection_index = 0
        infePayload.writeBytes("Exif".getBytes(StandardCharsets.US_ASCII));
        ByteArrayOutputStream infe = wrapBox("infe", infePayload.toByteArray());

        ByteArrayOutputStream iinfPayload = new ByteArrayOutputStream();
        writeU32BE(iinfPayload, 0); // version 0, flags 0
        iinfPayload.write(0); iinfPayload.write(1); // entry_count = 1
        iinfPayload.writeBytes(infe.toByteArray());
        ByteArrayOutputStream iinf = wrapBox("iinf", iinfPayload.toByteArray());

        ByteArrayOutputStream ipco = wrapBox("ipco", ispe.toByteArray());
        ByteArrayOutputStream iprp = wrapBox("iprp", ipco.toByteArray());
        ByteArrayOutputStream metaPayload = new ByteArrayOutputStream();
        writeU32BE(metaPayload, 0);
        metaPayload.writeBytes(iprp.toByteArray());
        metaPayload.writeBytes(iinf.toByteArray());
        ByteArrayOutputStream meta = wrapBox("meta", metaPayload.toByteArray());

        ByteArrayOutputStream full = new ByteArrayOutputStream();
        full.writeBytes(buildFtypBox("avif", "mif1avif"));
        full.writeBytes(meta.toByteArray());
        return full.toByteArray();
    }

    private ByteArrayOutputStream wrapBox(String type, byte[] payload) {
        ByteArrayOutputStream box = new ByteArrayOutputStream(8 + payload.length);
        writeU32BE(box, 8 + payload.length);
        box.writeBytes(type.getBytes(StandardCharsets.US_ASCII));
        box.writeBytes(payload);
        return box;
    }

    private void writeU32BE(ByteArrayOutputStream out, int v) {
        out.write((v >> 24) & 0xFF);
        out.write((v >> 16) & 0xFF);
        out.write((v >> 8) & 0xFF);
        out.write(v & 0xFF);
    }
}
