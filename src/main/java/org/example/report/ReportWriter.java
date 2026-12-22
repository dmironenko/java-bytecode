package org.example.report;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonIOException;
import java.io.IOException;
import java.io.PrintStream;
import java.io.Writer;
import java.util.Locale;

public final class ReportWriter {
  private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

  public void writeJson(MetricsReport report, Writer output) throws IOException {
    try {
      gson.toJson(report, output);
    } catch (JsonIOException error) {
      if (error.getCause() instanceof IOException cause) {
        throw cause;
      }

      throw error;
    }
  }

  public void writeConsole(MetricsReport report, PrintStream out) {
    var jar = report.jar();
    out.printf("classes: %d%n", jar.classCount());
    out.printf("max inheritance depth: %d%n", jar.maxInheritanceDepth());
    out.printf(Locale.ROOT, "avg inheritance depth: %.3f%n", jar.avgInheritanceDepth());
    out.printf(Locale.ROOT, "avg overrides: %.3f%n", jar.avgOverriddenMethods());
    out.printf(Locale.ROOT, "avg fields: %.3f%n", jar.avgDeclaredFields());

    printAbc(out, "jar", jar.abc());
    for (var type : report.classes()) {
      out.printf(
          Locale.ROOT,
          "%s: depth=%d overrides=%d fields=%d%n",
          type.name(),
          type.inheritanceDepth(),
          type.overriddenMethods(),
          type.declaredFields());
      printAbc(out, "  abc", type.abc());
    }
    for (var type : report.interfaces()) {
      printAbc(out, type.name(), type.abc());
    }
  }

  private void printAbc(PrintStream out, String name, MetricsReport.Abc abc) {
    out.printf(
        Locale.ROOT,
        "%s: a=%d b=%d c=%d value=%.3f%n",
        name,
        abc.assignments(),
        abc.branches(),
        abc.conditions(),
        abc.magnitude());
  }
}
