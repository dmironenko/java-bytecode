package org.example.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.objectweb.asm.Opcodes.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;

class InstructionTest {
  private static final String EXAMPLE = "Example";
  private static final String OBJECT = "java/lang/Object";
  private static final String VOID_METHOD = "()V";

  @TempDir Path temp;

  @ParameterizedTest
  @MethodSource("jumpInstructions")
  void countsConditionalJumps(int opcode, int expected) throws IOException {
    var writer = new ClassWriter(0);
    writer.visit(V17, ACC_PUBLIC, EXAMPLE, null, OBJECT, null);

    var method = writer.visitMethod(ACC_PUBLIC, "test", VOID_METHOD, null, null);
    method.visitCode();

    var target = new Label();
    method.visitJumpInsn(opcode, target);
    method.visitLabel(target);
    method.visitInsn(RETURN);
    method.visitMaxs(2, 1);
    method.visitEnd();
    writer.visitEnd();

    Path input = jar(writer);

    var report = new JarProcessor().analyze(input);

    assertEquals(expected, report.jar().abc().conditions());
  }

  private static Stream<Arguments> jumpInstructions() {
    return Stream.of(
        Arguments.of(IFEQ, 1),
        Arguments.of(IFNE, 1),
        Arguments.of(IFLT, 1),
        Arguments.of(IFGE, 1),
        Arguments.of(IFGT, 1),
        Arguments.of(IFLE, 1),
        Arguments.of(IF_ICMPEQ, 1),
        Arguments.of(IF_ICMPNE, 1),
        Arguments.of(IF_ICMPLT, 1),
        Arguments.of(IF_ICMPGE, 1),
        Arguments.of(IF_ICMPGT, 1),
        Arguments.of(IF_ICMPLE, 1),
        Arguments.of(IF_ACMPEQ, 1),
        Arguments.of(IF_ACMPNE, 1),
        Arguments.of(IFNULL, 1),
        Arguments.of(IFNONNULL, 1),
        Arguments.of(GOTO, 0));
  }

  @Test
  void countsInvocationsSwitchesAndInitializers() throws IOException {
    var writer = new ClassWriter(0);
    writer.visit(V17, ACC_PUBLIC, EXAMPLE, null, OBJECT, null);

    var method = writer.visitMethod(ACC_PUBLIC, "<init>", VOID_METHOD, null, null);
    method.visitCode();
    method.visitMethodInsn(INVOKESPECIAL, OBJECT, "<init>", VOID_METHOD, false);
    method.visitInsn(RETURN);
    method.visitMaxs(1, 1);
    method.visitEnd();

    method = writer.visitMethod(ACC_STATIC, "<clinit>", VOID_METHOD, null, null);
    method.visitCode();
    method.visitMethodInsn(INVOKEVIRTUAL, OBJECT, "toString", "()Ljava/lang/String;", false);
    method.visitMethodInsn(INVOKESTATIC, EXAMPLE, "method", VOID_METHOD, false);
    method.visitMethodInsn(INVOKEINTERFACE, "java/lang/Runnable", "run", VOID_METHOD, true);
    method.visitInvokeDynamicInsn(
        "call", VOID_METHOD, new Handle(H_INVOKESTATIC, EXAMPLE, "bootstrap", VOID_METHOD, false));

    var target = new Label();
    method.visitTableSwitchInsn(0, 0, target, target);
    method.visitLookupSwitchInsn(target, new int[] {1}, new Label[] {target});
    method.visitLabel(target);
    method.visitInsn(RETURN);
    method.visitMaxs(2, 0);
    method.visitEnd();
    writer.visitEnd();

    Path input = jar(writer);

    var report = new JarProcessor().analyze(input);

    assertEquals(5, report.jar().abc().branches());
    assertEquals(2, report.jar().abc().conditions());
    assertEquals(Math.sqrt(29), report.jar().abc().magnitude());
  }

  private Path jar(ClassWriter writer) throws IOException {
    Path path = temp.resolve("input.jar");

    try (var output = new JarOutputStream(Files.newOutputStream(path))) {
      output.putNextEntry(new JarEntry("Example.class"));
      output.write(writer.toByteArray());
      output.closeEntry();
    }

    return path;
  }
}
