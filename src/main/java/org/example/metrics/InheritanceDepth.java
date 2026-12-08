package org.example.metrics;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.example.model.ClassData;

final class InheritanceDepth {
  int depth(ClassData type, Map<String, ClassData> types, Map<String, Integer> depths)
      throws IOException {
    List<ClassData> path = new ArrayList<>();
    Set<String> visited = new HashSet<>();
    ClassData current = type;

    while (current != null && !depths.containsKey(current.name())) {
      if (!visited.add(current.name())) {
        throw new IOException("cyclic inheritance: " + current.name());
      }

      path.add(current);
      current = types.get(current.parent());
    }

    int value = current == null ? -1 : depths.get(current.name());
    for (int i = path.size() - 1; i >= 0; i--) {
      value++;
      depths.put(path.get(i).name(), value);
    }

    return depths.get(type.name());
  }
}
