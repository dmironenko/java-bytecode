package org.example.metrics;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.example.bytecode.JarReader;
import org.example.model.ClassData;
import org.example.report.MetricsReport;
import org.example.report.MetricsReport.Abc;
import org.example.report.MetricsReport.ClassMetrics;
import org.example.report.MetricsReport.InterfaceMetrics;
import org.example.report.MetricsReport.JarMetrics;

public final class JarProcessor {
  public MetricsReport analyze(Path path) throws IOException {
    Map<String, ClassData> types = new JarReader().read(path);
    Map<String, Integer> depths = new HashMap<>();
    List<ClassMetrics> classes = new ArrayList<>();
    List<InterfaceMetrics> interfaces = new ArrayList<>();
    long assignments = 0;
    long branches = 0;
    long conditions = 0;
    long depthSum = 0;
    long overrideSum = 0;
    long fieldSum = 0;
    int maxDepth = 0;
    var inheritanceDepth = new InheritanceDepth();
    var overrideCounter = new OverrideCounter();

    for (ClassData type :
        types.values().stream().sorted((a, b) -> a.name().compareTo(b.name())).toList()) {
      Abc abc = type.abc();
      assignments += abc.assignments();
      branches += abc.branches();
      conditions += abc.conditions();

      String name = type.name().replace('/', '.');
      if (type.isInterface()) {
        interfaces.add(new InterfaceMetrics(name, abc));
        continue;
      }

      int depth = inheritanceDepth.depth(type, types, depths);
      int overrides = overrideCounter.countOverrides(type, types);
      classes.add(new ClassMetrics(name, depth, overrides, type.fields(), abc));
      maxDepth = Math.max(maxDepth, depth);
      depthSum += depth;
      overrideSum += overrides;
      fieldSum += type.fields();
    }

    int count = classes.size();
    double divisor = count == 0 ? 1 : count;
    return new MetricsReport(
        new JarMetrics(
            count,
            maxDepth,
            depthSum / divisor,
            overrideSum / divisor,
            fieldSum / divisor,
            new Abc(assignments, branches, conditions)),
        classes,
        interfaces);
  }
}
