package com.farmsight.identity.profile;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.http.MediaType;

/** The kinds of photo we accept, recognized by their first bytes and not by the file name. */
enum PhotoType {
  JPEG("jpg", MediaType.IMAGE_JPEG, "ffd8ff"),
  PNG("png", MediaType.IMAGE_PNG, "89504e470d0a1a0a");

  private final String extension;
  private final MediaType mediaType;
  private final byte[] start;

  PhotoType(String extension, MediaType mediaType, String start) {
    this.extension = extension;
    this.mediaType = mediaType;
    this.start = HexFormat.of().parseHex(start);
  }

  static Optional<PhotoType> ofContent(byte[] content) {
    return Arrays.stream(values()).filter(type -> type.fits(content)).findFirst();
  }

  static PhotoType ofFileName(String name) {
    return name.endsWith("." + PNG.extension) ? PNG : JPEG;
  }

  private boolean fits(byte[] content) {
    return content.length > start.length
        && Arrays.equals(content, 0, start.length, start, 0, start.length);
  }

  String extension() {
    return extension;
  }

  MediaType mediaType() {
    return mediaType;
  }
}
