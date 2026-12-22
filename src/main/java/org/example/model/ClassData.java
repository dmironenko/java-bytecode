package org.example.model;

import java.util.List;
import java.util.Map;
import org.example.report.MetricsReport.Abc;

public record ClassData(
    String name,
    String parent,
    List<String> interfaces,
    boolean isInterface,
    int fields,
    List<Method> methods,
    Map<MethodKey, MethodKey> bridges,
    Abc abc) {
  public record MethodKey(String name, String descriptor) {}

  public record Method(MethodKey key, int access) {}
}
