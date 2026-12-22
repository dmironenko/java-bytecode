package org.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {
  @TempDir Path temp;

  @Test
  void rejectsMissingArguments() {
    var errors = new ByteArrayOutputStream();
    var err = new PrintStream(errors, true, StandardCharsets.UTF_8);

    int status = Main.run(new String[0], System.out, err);

    assertEquals(2, status);
    assertTrue(errors.toString(StandardCharsets.UTF_8).startsWith("usage:"));
  }

  @Test
  void rejectsMissingInput() {
    var errors = new ByteArrayOutputStream();
    var err = new PrintStream(errors, true, StandardCharsets.UTF_8);
    String[] args = {
      temp.resolve("missing.jar").toString(), temp.resolve("output.json").toString()
    };

    int status = Main.run(args, System.out, err);

    assertEquals(1, status);
    assertTrue(errors.toString(StandardCharsets.UTF_8).startsWith("error:"));
  }

  @Test
  void rejectsInvalidJar() throws IOException {
    Path input = temp.resolve("invalid.jar");
    Files.writeString(input, "invalid jar");
    var errors = new ByteArrayOutputStream();
    var err = new PrintStream(errors, true, StandardCharsets.UTF_8);
    String[] args = {input.toString(), temp.resolve("output.json").toString()};

    int status = Main.run(args, System.out, err);

    assertEquals(1, status);
    assertTrue(errors.toString(StandardCharsets.UTF_8).startsWith("error:"));
  }

  @Test
  void rejectsUnwritableOutput() throws IOException {
    Path input = temp.resolve("input.jar");
    try (var jar = new JarOutputStream(Files.newOutputStream(input))) {
      jar.finish();
    }
    var errors = new ByteArrayOutputStream();
    var err = new PrintStream(errors, true, StandardCharsets.UTF_8);
    String[] args = {input.toString(), temp.resolve("missing/output.json").toString()};

    int status = Main.run(args, System.out, err);

    assertEquals(1, status);
    assertTrue(errors.toString(StandardCharsets.UTF_8).startsWith("error:"));
  }

  @Test
  void rejectsInputAsOutputWithoutDamagingIt() throws IOException {
    Path input = temp.resolve("input.jar");
    try (var jar = new JarOutputStream(Files.newOutputStream(input))) {
      jar.finish();
    }
    byte[] original = Files.readAllBytes(input);
    var errors = new ByteArrayOutputStream();
    var err = new PrintStream(errors, true, StandardCharsets.UTF_8);

    int status = Main.run(new String[] {input.toString(), input.toString()}, System.out, err);

    assertEquals(1, status);
    org.junit.jupiter.api.Assertions.assertArrayEquals(original, Files.readAllBytes(input));
  }
}
