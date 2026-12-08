package org.example.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.objectweb.asm.Opcodes.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;

class JarProcessorTest {
  private static final String OBJECT = "java/lang/Object";

  @TempDir Path temp;

  @Test
  void computesInheritanceAndAbcForJarClasses() throws IOException {
    Path jar = temp.resolve("metrics.jar");
    try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
      add(output, "example/Base.class", type("example/Base", OBJECT));
      add(output, "example/Child.class", child());
      add(output, "example/Contract.class", contract());
    }

    var report = new JarProcessor().analyze(jar);

    assertEquals(2, report.jar().classCount());
    assertEquals(1, report.jar().maxInheritanceDepth());
    assertEquals(0.5, report.jar().avgInheritanceDepth());
    assertEquals(1, report.classes().get(1).overriddenMethods());
    assertEquals(1, report.classes().get(1).abc().assignments());
    assertEquals(1, report.classes().get(1).abc().branches());
    assertEquals(1, report.classes().get(1).abc().conditions());
  }

  @ParameterizedTest
  @MethodSource("variableInstructions")
  void countsOnlyLocalVariableStores(int opcode, int expected) throws IOException {
    var writer = new ClassWriter(0);
    writer.visit(V17, ACC_PUBLIC, "example/Instructions", null, OBJECT, null);

    var method = writer.visitMethod(ACC_PUBLIC, "run", "()V", null, null);
    method.visitCode();
    method.visitVarInsn(opcode, 1);
    method.visitIincInsn(1, 1);
    method.visitInsn(RETURN);
    method.visitMaxs(2, 3);
    method.visitEnd();
    writer.visitEnd();

    Path jar = jar(Map.of("example/Instructions.class", writer.toByteArray()));

    var report = new JarProcessor().analyze(jar);

    assertEquals(expected, report.jar().abc().assignments());
  }

  private static Stream<Arguments> variableInstructions() {
    return Stream.of(
        Arguments.of(ISTORE, 1),
        Arguments.of(LSTORE, 1),
        Arguments.of(FSTORE, 1),
        Arguments.of(DSTORE, 1),
        Arguments.of(ASTORE, 1),
        Arguments.of(ILOAD, 0));
  }

  @ParameterizedTest
  @CsvSource({"0, 0.0", "1, 0.0", "2, 0.5", "3, 1.0"})
  void calculatesInheritanceDepth(int count, double expectedAverage) throws IOException {
    var entries = new java.util.LinkedHashMap<String, byte[]>();
    for (int i = 0; i < count; i++) {
      String name = "example/C" + i;
      String parent = i == 0 ? "missing/Parent" : "example/C" + (i - 1);
      entries.put(name + ".class", type(name, parent));
    }

    Path jar = jar(entries);

    var report = new JarProcessor().analyze(jar);

    assertEquals(count, report.jar().classCount());
    assertEquals(Math.max(0, count - 1), report.jar().maxInheritanceDepth());
    assertEquals(expectedAverage, report.jar().avgInheritanceDepth());
  }

  @Test
  void ignoresMetadataAndCountsGeneratedFields() throws IOException {
    var writer = new ClassWriter(0);
    writer.visit(V17, ACC_PUBLIC | ACC_ENUM, "example/Example", null, "java/lang/Enum", null);
    writer.visitField(ACC_STATIC | ACC_SYNTHETIC, "generated", "I", null, null).visitEnd();
    writer.visitField(ACC_PRIVATE, "field", "I", null, null).visitEnd();
    writer.visitEnd();

    Path jar =
        jar(
            Map.of(
                "example/Example.class",
                writer.toByteArray(),
                "META-INF/versions/21/example/Example.class",
                new byte[] {1}));

    var report = new JarProcessor().analyze(jar);

    assertEquals(1, report.jar().classCount());
    assertEquals(2, report.classes().get(0).declaredFields());
    assertEquals(2.0, report.jar().avgDeclaredFields());
  }

  @ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(
      strings = {
        "package-info.class",
        "example/package-info.class",
        "module-info.class",
        "example/module-info.class"
      })
  void ignoresMetadataInAnyDirectory(String entryName) throws IOException {
    Path jar = jar(Map.of(entryName, new byte[] {1}));

    var report = new JarProcessor().analyze(jar);

    assertEquals(0, report.jar().classCount());
  }

  @ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(strings = {"package-info", "module-info"})
  void ignoresMetadataByInternalName(String className) throws IOException {
    Path jar = jar(Map.of("renamed.class", type("example/" + className, OBJECT)));

    var report = new JarProcessor().analyze(jar);

    assertEquals(0, report.jar().classCount());
  }

  @Test
  void rejectsBrokenClass() throws IOException {
    Path jar = jar(Map.of("Broken.class", new byte[] {1, 2, 3}));

    var error = assertThrows(IOException.class, () -> new JarProcessor().analyze(jar));

    org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("Broken.class"));
  }

  @Test
  void rejectsCyclicInheritance() throws IOException {
    Path jar = jar(Map.of("A.class", type("A", "B"), "B.class", type("B", "A")));

    var error = assertThrows(IOException.class, () -> new JarProcessor().analyze(jar));

    org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("cyclic inheritance"));
  }

  private Path jar(Map<String, byte[]> entries) throws IOException {
    Path jar = temp.resolve("input.jar");
    try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
      for (var entry : entries.entrySet()) {
        add(output, entry.getKey(), entry.getValue());
      }
    }

    return jar;
  }

  private byte[] type(String name, String parent) {
    var writer = new ClassWriter(0);
    writer.visit(V17, ACC_PUBLIC | ACC_SUPER, name, null, parent, null);
    writer.visitMethod(ACC_PUBLIC, "value", "()I", null, null).visitEnd();

    writer.visitEnd();
    return writer.toByteArray();
  }

  private byte[] child() {
    var writer = new ClassWriter(0);
    writer.visit(
        V17,
        ACC_PUBLIC | ACC_SUPER,
        "example/Child",
        null,
        "example/Base",
        new String[] {"example/Contract"});
    var method = writer.visitMethod(ACC_PUBLIC, "value", "()I", null, null);
    method.visitCode();
    method.visitInsn(ICONST_1);
    method.visitVarInsn(ISTORE, 1);
    var label = new Label();
    method.visitJumpInsn(IFEQ, label);
    method.visitMethodInsn(INVOKESTATIC, "example/Child", "helper", "()V", false);
    method.visitLabel(label);
    method.visitInsn(ICONST_0);
    method.visitInsn(IRETURN);
    method.visitMaxs(1, 2);
    method.visitEnd();
    writer.visitEnd();
    return writer.toByteArray();
  }

  private byte[] contract() {
    var writer = new ClassWriter(0);
    writer.visit(
        V17, ACC_PUBLIC | ACC_INTERFACE | ACC_ABSTRACT, "example/Contract", null, OBJECT, null);
    writer.visitMethod(ACC_PUBLIC | ACC_ABSTRACT, "value", "()I", null, null).visitEnd();
    writer.visitEnd();
    return writer.toByteArray();
  }

  private void add(JarOutputStream output, String name, byte[] bytes) throws IOException {
    output.putNextEntry(new JarEntry(name));
    output.write(bytes);
    output.closeEntry();
  }
}
