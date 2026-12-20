package com.zyntro.api.media.service;

import com.zyntro.api.common.exception.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Set;

@Service
public class ImageSanitizationService {

    public static final int MAX_DIMENSION = 4096;
    public static final long MAX_PIXELS = 16_000_000L;

    public record SanitizedImage(
            byte[] bytes,
            String contentType,
            int width,
            int height,
            boolean exifStripped
    ) {
    }

    public String detectVerifiedImageType(byte[] b) {
        if (b == null) {
            return null;
        }
        if (b.length >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "image/png";
        }
        if (b.length >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        if (isAvifSignature(b)) {
            return "image/avif";
        }
        return null;
    }

    public boolean matchesDeclaredMagicBytes(String contentType, byte[] b) {
        if (contentType == null) {
            return false;
        }
        String detected = detectVerifiedImageType(b);
        return contentType.equals(detected);
    }

    public SanitizedImage sanitize(byte[] rawBytes, long maxFileSizeBytes, Set<String> allowedContentTypes) {
        if (rawBytes == null || rawBytes.length == 0 || rawBytes.length > maxFileSizeBytes) {
            throw new AppException(
                    "MEDIA_TOO_LARGE",
                    "Image file size must be between 1 byte and " + maxFileSizeBytes + " bytes.",
                    HttpStatus.BAD_REQUEST
            );
        }

        String detectedType = detectVerifiedImageType(rawBytes);
        if (detectedType == null || !allowedContentTypes.contains(detectedType)) {
            throw new AppException(
                    "INVALID_MEDIA_TYPE",
                    "Uploaded file is not a supported image format.",
                    HttpStatus.BAD_REQUEST
            );
        }

        return switch (detectedType) {
            case "image/jpeg" -> sanitizeWithImageIo(rawBytes, "jpeg", "image/jpeg", true);
            case "image/png" -> sanitizeWithImageIo(rawBytes, "png", "image/png", false);
            case "image/webp" -> sanitizeWebp(rawBytes);
            case "image/avif" -> sanitizeAvif(rawBytes);
            default -> throw new AppException(
                    "INVALID_MEDIA_TYPE",
                    "Unsupported image format.",
                    HttpStatus.BAD_REQUEST
            );
        };
    }

    private boolean isAvifSignature(byte[] b) {
        if (b.length < 12) {
            return false;
        }
        if (b[4] != 'f' || b[5] != 't' || b[6] != 'y' || b[7] != 'p') {
            return false;
        }
        long boxSize = readUInt32BE(b, 0);
        int limit = (boxSize >= 12 && boxSize < b.length) ? (int) boxSize : b.length;
        limit = Math.min(limit, 32);

        if (isAvifBrand(b, 8)) {
            return true;
        }
        for (int offset = 16; offset + 4 <= limit; offset += 4) {
            if (isAvifBrand(b, offset)) {
                return true;
            }
        }
        return false;
    }

    private boolean isAvifBrand(byte[] b, int offset) {
        return b[offset] == 'a'
                && b[offset + 1] == 'v'
                && b[offset + 2] == 'i'
                && (b[offset + 3] == 'f' || b[offset + 3] == 's');
    }

    private SanitizedImage sanitizeWithImageIo(byte[] rawBytes, String format, String contentType, boolean opaqueRgb) {
        ImageReader reader = null;
        ImageWriter writer = null;
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(rawBytes))) {
            if (iis == null) {
                throw corruptedImage();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(format);
            if (!readers.hasNext()) {
                throw new AppException(
                        "INVALID_MEDIA_TYPE",
                        "Image decoder unavailable for format '" + format + "'.",
                        HttpStatus.BAD_REQUEST
                );
            }
            reader = readers.next();
            reader.setInput(iis, true, true);

            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            validateDimensions(width, height);

            BufferedImage decoded = reader.read(0);
            if (decoded == null) {
                throw corruptedImage();
            }

            int targetType = opaqueRgb ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB;
            BufferedImage clean = new BufferedImage(width, height, targetType);
            Graphics2D g = clean.createGraphics();
            try {
                if (opaqueRgb) {
                    g.setColor(Color.WHITE);
                    g.fillRect(0, 0, width, height);
                }
                g.drawImage(decoded, 0, 0, null);
            } finally {
                g.dispose();
            }
            decoded = null;

            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(rawBytes.length, 262_144));
            Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName(format);
            if (!writers.hasNext()) {
                throw corruptedImage();
            }
            writer = writers.next();
            try (MemoryCacheImageOutputStream ios = new MemoryCacheImageOutputStream(out)) {
                writer.setOutput(ios);
                ImageWriteParam param = writer.getDefaultWriteParam();
                if (opaqueRgb && param.canWriteCompressed()) {
                    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionQuality(0.90f);
                }
                writer.write(null, new IIOImage(clean, null, null), param);
                ios.flush();
            }
            return new SanitizedImage(out.toByteArray(), contentType, width, height, true);
        } catch (AppException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw corruptedImage();
        } finally {
            if (reader != null) {
                reader.dispose();
            }
            if (writer != null) {
                writer.dispose();
            }
        }
    }

    private SanitizedImage sanitizeWebp(byte[] rawBytes) {
        if (rawBytes.length < 20) {
            throw corruptedImage();
        }
        int width = 0;
        int height = 0;
        ByteArrayOutputStream chunksOut = new ByteArrayOutputStream(rawBytes.length);
        int pos = 12;
        while (pos + 8 <= rawBytes.length) {
            String fourCc = new String(rawBytes, pos, 4, StandardCharsets.US_ASCII);
            long chunkSize = readUInt32LE(rawBytes, pos + 4);
            long paddedSize = chunkSize + (chunkSize & 1L);
            if (pos + 8L + chunkSize > rawBytes.length) {
                throw corruptedImage();
            }
            int payloadStart = pos + 8;
            int chunkLen = (int) chunkSize;
            int totalChunkLen = (int) Math.min(rawBytes.length - pos, 8L + paddedSize);

            if ("VP8X".equals(fourCc) && chunkLen >= 10) {
                width = 1 + readUInt24LE(rawBytes, payloadStart + 4);
                height = 1 + readUInt24LE(rawBytes, payloadStart + 7);
                byte[] copy = Arrays.copyOfRange(rawBytes, pos, pos + totalChunkLen);
                // Clear EXIF (bit 3 = 0x08) and XMP (bit 2 = 0x04) flags in VP8X header.
                copy[8] = (byte) (copy[8] & ~0x0C);
                chunksOut.writeBytes(copy);
            } else if ("VP8 ".equals(fourCc) && chunkLen >= 10) {
                if (width == 0 && (rawBytes[payloadStart + 3] & 0xFF) == 0x9D
                        && (rawBytes[payloadStart + 4] & 0xFF) == 0x01
                        && (rawBytes[payloadStart + 5] & 0xFF) == 0x2A) {
                    width = readUInt16LE(rawBytes, payloadStart + 6) & 0x3FFF;
                    height = readUInt16LE(rawBytes, payloadStart + 8) & 0x3FFF;
                }
                chunksOut.write(rawBytes, pos, totalChunkLen);
            } else if ("VP8L".equals(fourCc) && chunkLen >= 5 && (rawBytes[payloadStart] & 0xFF) == 0x2F) {
                if (width == 0) {
                    long bits = readUInt32LE(rawBytes, payloadStart + 1);
                    width = 1 + (int) (bits & 0x3FFF);
                    height = 1 + (int) ((bits >> 14) & 0x3FFF);
                }
                chunksOut.write(rawBytes, pos, totalChunkLen);
            } else if ("EXIF".equals(fourCc) || "XMP ".equals(fourCc)) {
                // Intentionally dropped to strip GPS/EXIF/XMP metadata.
            } else {
                chunksOut.write(rawBytes, pos, totalChunkLen);
            }
            pos += totalChunkLen;
        }

        validateDimensions(width, height);
        byte[] body = chunksOut.toByteArray();
        byte[] result = new byte[12 + body.length];
        result[0] = 'R'; result[1] = 'I'; result[2] = 'F'; result[3] = 'F';
        writeUInt32LE(result, 4, 4L + body.length);
        result[8] = 'W'; result[9] = 'E'; result[10] = 'B'; result[11] = 'P';
        System.arraycopy(body, 0, result, 12, body.length);
        return new SanitizedImage(result, "image/webp", width, height, true);
    }

    private SanitizedImage sanitizeAvif(byte[] rawBytes) {
        int[] dims = findAvifIspeDimensions(rawBytes, 0, rawBytes.length);
        if (dims == null) {
            throw corruptedImage();
        }
        validateDimensions(dims[0], dims[1]);
        if (containsAvifEmbeddedMetadata(rawBytes, 0, rawBytes.length)) {
            throw new AppException(
                    "MEDIA_METADATA_UNSUPPORTED",
                    "AVIF images with embedded EXIF/XMP metadata items are not supported; please re-export without metadata or upload JPEG/PNG/WebP.",
                    HttpStatus.BAD_REQUEST
            );
        }
        byte[] cleaned = overwriteAvifMetadataBoxesWithFree(rawBytes);
        return new SanitizedImage(cleaned, "image/avif", dims[0], dims[1], true);
    }

    private boolean containsAvifEmbeddedMetadata(byte[] b, int start, int end) {
        int pos = start;
        while (pos + 8 <= end) {
            long size = readUInt32BE(b, pos);
            int headerLen = 8;
            if (size == 1) {
                if (pos + 16 > end) return false;
                size = readUInt64BE(b, pos + 8);
                headerLen = 16;
            } else if (size == 0) {
                size = end - pos;
            }
            if (size < headerLen || pos + size > end) {
                return false;
            }
            String type = new String(b, pos + 4, 4, StandardCharsets.US_ASCII);
            int boxEnd = (int) (pos + size);
            int contentStart = pos + headerLen;

            if ("meta".equals(type) && boxEnd - contentStart >= 4) {
                if (containsAvifEmbeddedMetadata(b, contentStart + 4, boxEnd)) {
                    return true;
                }
            } else if ("iinf".equals(type) && boxEnd - contentStart >= 6) {
                int version = b[contentStart] & 0xFF;
                int entriesOffset = contentStart + (version == 0 ? 6 : 8);
                if (entriesOffset < boxEnd && containsAvifEmbeddedMetadata(b, entriesOffset, boxEnd)) {
                    return true;
                }
            } else if ("infe".equals(type) && boxEnd - contentStart >= 12) {
                int version = b[contentStart] & 0xFF;
                int typeOffset = contentStart + (version >= 3 ? 12 : 8);
                if (typeOffset + 4 <= boxEnd) {
                    String itemType = new String(b, typeOffset, 4, StandardCharsets.US_ASCII);
                    if ("Exif".equals(itemType)) {
                        return true;
                    }
                    if ("mime".equals(itemType)) {
                        String rest = new String(b, typeOffset + 4, boxEnd - (typeOffset + 4), StandardCharsets.US_ASCII)
                                .toLowerCase(java.util.Locale.ROOT);
                        if (rest.contains("application/rdf+xml") || rest.contains("xmp")) {
                            return true;
                        }
                    }
                }
            }
            pos = boxEnd;
        }
        return false;
    }

    private int[] findAvifIspeDimensions(byte[] b, int start, int end) {
        int pos = start;
        while (pos + 8 <= end) {
            long size = readUInt32BE(b, pos);
            int headerLen = 8;
            if (size == 1) {
                if (pos + 16 > end) return null;
                size = readUInt64BE(b, pos + 8);
                headerLen = 16;
            } else if (size == 0) {
                size = end - pos;
            }
            if (size < headerLen || pos + size > end) {
                return null;
            }
            String type = new String(b, pos + 4, 4, StandardCharsets.US_ASCII);
            int boxEnd = (int) (pos + size);
            int contentStart = pos + headerLen;

            if ("ispe".equals(type) && boxEnd - contentStart >= 12) {
                int w = (int) readUInt32BE(b, contentStart + 4);
                int h = (int) readUInt32BE(b, contentStart + 8);
                return new int[]{w, h};
            }
            if ("meta".equals(type) && boxEnd - contentStart >= 4) {
                int[] nested = findAvifIspeDimensions(b, contentStart + 4, boxEnd);
                if (nested != null) return nested;
            } else if ("iprp".equals(type) || "ipco".equals(type)) {
                int[] nested = findAvifIspeDimensions(b, contentStart, boxEnd);
                if (nested != null) return nested;
            }
            pos = boxEnd;
        }
        return null;
    }

    private byte[] overwriteAvifMetadataBoxesWithFree(byte[] b) {
        byte[] copy = Arrays.copyOf(b, b.length);
        int pos = 0;
        while (pos + 8 <= copy.length) {
            long size = readUInt32BE(copy, pos);
            int headerLen = 8;
            if (size == 1 && pos + 16 <= copy.length) {
                size = readUInt64BE(copy, pos + 8);
                headerLen = 16;
            } else if (size == 0) {
                size = copy.length - pos;
            }
            if (size < headerLen || pos + size > copy.length) {
                throw corruptedImage();
            }
            String type = new String(copy, pos + 4, 4, StandardCharsets.US_ASCII);
            int boxLen = (int) size;
            if ("Exif".equals(type) || "uuid".equals(type)) {
                // Preserve exact box length so downstream ISO-BMFF iloc byte offsets remain valid.
                copy[pos + 4] = 'f';
                copy[pos + 5] = 'r';
                copy[pos + 6] = 'e';
                copy[pos + 7] = 'e';
                Arrays.fill(copy, pos + headerLen, pos + boxLen, (byte) 0);
            }
            pos += boxLen;
        }
        return copy;
    }

    private void validateDimensions(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw corruptedImage();
        }
        if (width > MAX_DIMENSION || height > MAX_DIMENSION || (long) width * (long) height > MAX_PIXELS) {
            throw new AppException(
                    "MEDIA_DIMENSIONS_EXCEEDED",
                    "Image dimensions must not exceed " + MAX_DIMENSION + "x" + MAX_DIMENSION + " or 16 megapixels.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private AppException corruptedImage() {
        return new AppException(
                "MEDIA_CORRUPTED",
                "Uploaded image file is corrupted or unreadable.",
                HttpStatus.BAD_REQUEST
        );
    }

    private long readUInt32BE(byte[] b, int o) {
        return ((long) (b[o] & 0xFF) << 24)
                | ((long) (b[o + 1] & 0xFF) << 16)
                | ((long) (b[o + 2] & 0xFF) << 8)
                | (b[o + 3] & 0xFFL);
    }

    private long readUInt64BE(byte[] b, int o) {
        return (readUInt32BE(b, o) << 32) | readUInt32BE(b, o + 4);
    }

    private long readUInt32LE(byte[] b, int o) {
        return (b[o] & 0xFFL)
                | ((long) (b[o + 1] & 0xFF) << 8)
                | ((long) (b[o + 2] & 0xFF) << 16)
                | ((long) (b[o + 3] & 0xFF) << 24);
    }

    private int readUInt24LE(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16);
    }

    private int readUInt16LE(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8);
    }

    private void writeUInt32LE(byte[] b, int o, long v) {
        b[o] = (byte) (v & 0xFF);
        b[o + 1] = (byte) ((v >> 8) & 0xFF);
        b[o + 2] = (byte) ((v >> 16) & 0xFF);
        b[o + 3] = (byte) ((v >> 24) & 0xFF);
    }
}
