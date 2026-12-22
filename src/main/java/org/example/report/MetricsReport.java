package org.example.report;

import java.util.List;

public record MetricsReport(
    JarMetrics jar, List<ClassMetrics> classes, List<InterfaceMetrics> interfaces) {
  public MetricsReport {
    classes = List.copyOf(classes);
    interfaces = List.copyOf(interfaces);
  }

  public record Abc(long assignments, long branches, long conditions, double magnitude) {
    public Abc(long assignments, long branches, long conditions) {
      this(
          assignments,
          branches,
          conditions,
          Math.hypot(Math.hypot(assignments, branches), conditions));
    }
  }

  public record JarMetrics(
      int classCount,
      int maxInheritanceDepth,
      double avgInheritanceDepth,
      double avgOverriddenMethods,
      double avgDeclaredFields,
      Abc abc) {}

  public record ClassMetrics(
      String name, int inheritanceDepth, int overriddenMethods, int declaredFields, Abc abc) {}

  public record InterfaceMetrics(String name, Abc abc) {}
}
