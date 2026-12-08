package org.example.metrics;

import static org.objectweb.asm.Opcodes.ACC_FINAL;
import static org.objectweb.asm.Opcodes.ACC_PRIVATE;
import static org.objectweb.asm.Opcodes.ACC_PROTECTED;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.ACC_STATIC;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.example.model.ClassData;
import org.example.model.ClassData.Method;
import org.example.model.ClassData.MethodKey;

final class OverrideCounter {
  int countOverrides(ClassData type, Map<String, ClassData> types) {
    Set<MethodKey> overridden = new HashSet<>();
    Set<String> visited = new HashSet<>();
    ArrayDeque<String> pending = new ArrayDeque<>();

    if (type.parent() != null) {
      pending.add(type.parent());
    }

    pending.addAll(type.interfaces());

    while (!pending.isEmpty()) {
      String name = pending.removeFirst();
      ClassData ancestor = types.get(name);
      if (ancestor == null || !visited.add(name)) {
        continue;
      }

      for (Method method : ancestor.methods()) {
        if (!isAccessible(type, ancestor, method)) {
          continue;
        }

        MethodKey key = type.bridges().getOrDefault(method.key(), method.key());
        for (Method declared : type.methods()) {
          if (declared.key().equals(key)) {
            overridden.add(key);
          }
        }
      }

      if (ancestor.parent() != null && !ancestor.isInterface()) {
        pending.add(ancestor.parent());
      }

      pending.addAll(ancestor.interfaces());
    }

    return overridden.size();
  }

  private boolean isAccessible(ClassData type, ClassData ancestor, Method method) {
    int access = method.access();

    if ((access & (ACC_PRIVATE | ACC_STATIC | ACC_FINAL)) != 0) {
      return false;
    }

    if ((access & (ACC_PUBLIC | ACC_PROTECTED)) != 0) {
      return true;
    }

    return packageName(type.name()).equals(packageName(ancestor.name()));
  }

  private String packageName(String name) {
    return name.substring(0, name.lastIndexOf('/') + 1);
  }
}
