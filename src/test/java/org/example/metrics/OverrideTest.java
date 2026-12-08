package org.example.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.example.metrics.fixtures.other.Middle;
import org.example.metrics.fixtures.other.OtherChild;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OverrideTest {
  @TempDir Path temp;

  interface Mapper<T> {
    T map(T value);
  }

  static class Parent {
    public Number value() {
      return 1;
    }

    private void hidden() {}

    public static void utility() {}

    public void overloaded(int value) {}
  }

  static class Child extends Parent implements Mapper<String> {
    @Override
    public String map(String value) {
      return value;
    }

    public String map(Integer value) {
      return value.toString();
    }

    @Override
    public Integer value() {
      return 2;
    }

    public void hidden() {}

    public void overloaded(String value) {}
  }

  @Test
  void countsPackagePrivateOverrideAcrossIntermediatePackage() throws IOException {
    Path input = temp.resolve("packages.jar");
    Class<?>[] classes = {
      org.example.metrics.fixtures.parent.Parent.class,
      Middle.class,
      org.example.metrics.fixtures.parent.Child.class,
      OtherChild.class
    };

    try (var jar = new JarOutputStream(Files.newOutputStream(input))) {
      for (Class<?> type : classes) {
        String name = type.getName().replace('.', '/') + ".class";
        jar.putNextEntry(new JarEntry(name));
        try (var bytes = type.getResourceAsStream("/" + name)) {
          bytes.transferTo(jar);
        }
        jar.closeEntry();
      }
    }

    var report = new JarProcessor().analyze(input);

    assertEquals(
        1,
        report.classes().stream()
            .filter(
                type ->
                    type.name().equals(org.example.metrics.fixtures.parent.Child.class.getName()))
            .findFirst()
            .orElseThrow()
            .overriddenMethods());
    assertEquals(
        0,
        report.classes().stream()
            .filter(type -> type.name().equals(OtherChild.class.getName()))
            .findFirst()
            .orElseThrow()
            .overriddenMethods());
  }

  @Test
  void countsGenericAndCovariantOverridesWithoutCountingOverloads() throws IOException {
    Path input = temp.resolve("types.jar");
    try (var jar = new JarOutputStream(Files.newOutputStream(input))) {
      for (Class<?> type : new Class<?>[] {Mapper.class, Parent.class, Child.class}) {
        String name = type.getName().replace('.', '/') + ".class";
        jar.putNextEntry(new JarEntry(name));
        try (var bytes = type.getResourceAsStream("/" + name)) {
          bytes.transferTo(jar);
        }
        jar.closeEntry();
      }
    }

    var report = new JarProcessor().analyze(input);

    assertEquals(
        2,
        report.classes().stream()
            .filter(c -> c.name().equals(Child.class.getName()))
            .findFirst()
            .orElseThrow()
            .overriddenMethods());
    assertEquals(1, report.interfaces().size());
  }
}
