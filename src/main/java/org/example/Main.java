package org.example;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import org.example.metrics.JarProcessor;
import org.example.report.ReportWriter;

public final class Main {
  private static final int ARGUMENT_COUNT = 2;

  public static void main(String[] args) {
    int status = run(args, System.out, System.err);

    if (status != 0) {
      System.exit(status);
    }
  }

  static int run(String[] args, PrintStream out, PrintStream err) {
    if (args.length != ARGUMENT_COUNT) {
      err.println("usage: java-bytecode <input.jar> <output.json>");
      return 2;
    }

    try {
      Path input = Path.of(args[0]);
      Path output = Path.of(args[1]);

      if (input.toAbsolutePath().normalize().equals(output.toAbsolutePath().normalize())
          || (Files.exists(output) && Files.isSameFile(input, output))) {
        throw new IOException("input and output must be different files");
      }

      var report = new JarProcessor().analyze(input);
      var writer = new ReportWriter();
      try (var outputWriter = Files.newBufferedWriter(output)) {
        writer.writeJson(report, outputWriter);
      }

      writer.writeConsole(report, out);
      return 0;
    } catch (IOException | InvalidPathException | SecurityException e) {
      err.println("error: " + e.getMessage());
      return 1;
    }
  }
}
