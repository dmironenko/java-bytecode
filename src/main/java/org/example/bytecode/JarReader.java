package org.example.bytecode;

import static org.objectweb.asm.Opcodes.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import org.example.model.ClassData;
import org.example.model.ClassData.Method;
import org.example.model.ClassData.MethodKey;
import org.example.report.MetricsReport.Abc;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;

public final class JarReader {
  private static final String CLASS_SUFFIX = ".class";
  private static final String MODULE_INFO = "module-info";
  private static final String PACKAGE_INFO = "package-info";
  private static final String VERSIONED_ENTRIES = "META-INF/versions/";
  private static final String MACOS_METADATA = "__MACOSX/";
  private static final String APPLEDOUBLE_PREFIX = "._";

  public Map<String, ClassData> read(Path path) throws IOException {
    Map<String, ClassData> classes = new HashMap<>();
    try (JarFile jar = new JarFile(path.toFile(), false)) {
      var entries = jar.entries();
      while (entries.hasMoreElements()) {
        var entry = entries.nextElement();
        String name = entry.getName();
        String fileName = simpleName(name);
        if (entry.isDirectory()
            || !fileName.endsWith(CLASS_SUFFIX)
            || name.startsWith(VERSIONED_ENTRIES)
            || name.startsWith(MACOS_METADATA)
            || fileName.startsWith(APPLEDOUBLE_PREFIX)
            || isMetadata(fileName.substring(0, fileName.length() - CLASS_SUFFIX.length()))) {
          continue;
        }

        try (var input = jar.getInputStream(entry)) {
          var visitor = new ClassCollector();
          new ClassReader(input).accept(visitor, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);

          ClassData info = visitor.result();
          if (isMetadata(simpleName(info.name()))) {
            continue;
          }

          if (classes.putIfAbsent(info.name(), info) != null) {
            throw new IOException("duplicate class: " + info.name());
          }
        } catch (IllegalArgumentException
            | IndexOutOfBoundsException
            | NegativeArraySizeException e) {
          throw new IOException("cannot read class entry " + name + ": " + e.getMessage(), e);
        }
      }
    }
    return classes;
  }

  private static String simpleName(String name) {
    return name.substring(name.lastIndexOf('/') + 1);
  }

  private static boolean isMetadata(String name) {
    return name.equals(MODULE_INFO) || name.equals(PACKAGE_INFO);
  }

  private static final class ClassCollector extends ClassVisitor {
    private String name;
    private String parent;
    private List<String> interfaces;
    private boolean isInterface;
    private int fields;
    private long assignments;
    private long branches;
    private long conditions;
    private final List<Method> methods = new ArrayList<>();
    private final Map<MethodKey, MethodKey> bridges = new HashMap<>();

    ClassCollector() {
      super(ASM9);
    }

    @Override
    public void visit(
        int version,
        int access,
        String name,
        String signature,
        String superName,
        String[] interfaces) {
      this.name = name;
      parent = superName;
      this.interfaces = List.of(interfaces);
      isInterface = (access & ACC_INTERFACE) != 0;
    }

    @Override
    public FieldVisitor visitField(
        int access, String name, String descriptor, String signature, Object value) {
      fields++;
      return null;
    }

    @Override
    public MethodVisitor visitMethod(
        int access, String name, String descriptor, String signature, String[] exceptions) {
      MethodKey key = new MethodKey(name, descriptor);
      if (!name.startsWith("<")
          && (access & (ACC_STATIC | ACC_PRIVATE | ACC_SYNTHETIC | ACC_BRIDGE)) == 0) {
        methods.add(new Method(key, access));
      }

      return new MethodVisitor(ASM9) {
        @Override
        public void visitVarInsn(int opcode, int var) {
          if (opcode >= ISTORE && opcode <= ASTORE) {
            assignments++;
          }
        }

        @Override
        public void visitMethodInsn(
            int opcode,
            String owner,
            String targetName,
            String targetDescriptor,
            boolean targetInterface) {
          branches++;
          if ((access & ACC_BRIDGE) != 0
              && owner.equals(ClassCollector.this.name)
              && targetName.equals(name)) {
            bridges.put(key, new MethodKey(targetName, targetDescriptor));
          }
        }

        @Override
        public void visitInvokeDynamicInsn(
            String name, String descriptor, Handle bootstrap, Object... arguments) {
          branches++;
        }

        @Override
        public void visitJumpInsn(int opcode, Label label) {
          if ((opcode >= IFEQ && opcode <= IF_ACMPNE) || opcode == IFNULL || opcode == IFNONNULL) {
            conditions++;
          }
        }

        @Override
        public void visitTableSwitchInsn(int min, int max, Label dflt, Label... labels) {
          conditions++;
        }

        @Override
        public void visitLookupSwitchInsn(Label dflt, int[] keys, Label[] labels) {
          conditions++;
        }
      };
    }

    ClassData result() {
      return new ClassData(
          name,
          parent,
          interfaces,
          isInterface,
          fields,
          List.copyOf(methods),
          Map.copyOf(bridges),
          new Abc(assignments, branches, conditions));
    }
  }
}
