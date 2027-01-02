package com.farmsight.identity.profile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Keeps photos as files. Their names are made here and never come from the user. */
@Component
public class PhotoStore {

  private static final Logger log = LoggerFactory.getLogger(PhotoStore.class);

  private final Path directory;

  PhotoStore(@Value("${farmsight.photos.directory}") Path directory) {
    this.directory = directory;
  }

  /** Returns the name to keep in the database. */
  String save(byte[] content, PhotoType type) throws IOException {
    Files.createDirectories(directory);
    var name = UUID.randomUUID() + "." + type.extension();
    Files.write(directory.resolve(name), content);
    return name;
  }

  Path find(String name) {
    return directory.resolve(name);
  }

  /** A file that stays behind wastes space but harms nobody, so the request still succeeds. */
  public void delete(String name) {
    try {
      Files.deleteIfExists(directory.resolve(name));
    } catch (IOException e) {
      log.warn("The old photo {} could not be deleted", name, e);
    }
  }
}
