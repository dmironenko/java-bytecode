package org.example.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.StringWriter;
import java.io.Writer;
import java.util.List;
import org.example.report.MetricsReport.Abc;
import org.example.report.MetricsReport.ClassMetrics;
import org.example.report.MetricsReport.JarMetrics;
import org.junit.jupiter.api.Test;

class ReportWriterTest {
  @Test
  void writesJsonWithoutClosingCallerWriter() throws IOException {
    var report =
        new MetricsReport(new JarMetrics(0, 0, 0, 0, 0, new Abc(0, 0, 0)), List.of(), List.of());
    try (var output = new TrackingWriter()) {

      new ReportWriter().writeJson(report, output);

      assertTrue(output.toString().contains("\"classCount\": 0"));
      assertFalse(output.closed);
      output.write(" ");
    }
  }

  @Test
  void escapesNamesInJson() throws IOException {
    var abc = new Abc(1, 2, 3);
    var report =
        new MetricsReport(
            new JarMetrics(1, 0, 0, 0, 0, abc),
            List.of(new ClassMetrics("a\"b\\c\n\t", 0, 0, 0, abc)),
            List.of());
    var output = new StringWriter();

    new ReportWriter().writeJson(report, output);

    assertEquals(
        "a\"b\\c\n\t",
        JsonParser.parseString(output.toString())
            .getAsJsonObject()
            .getAsJsonArray("classes")
            .get(0)
            .getAsJsonObject()
            .get("name")
            .getAsString());
  }

  @Test
  void propagatesWriteFailure() throws IOException {
    var report =
        new MetricsReport(new JarMetrics(0, 0, 0, 0, 0, new Abc(0, 0, 0)), List.of(), List.of());
    try (Writer output =
        new Writer() {
          @Override
          public void write(char[] chars, int offset, int length) throws IOException {
            throw new IOException("write failed");
          }

          @Override
          public void flush() {}

          @Override
          public void close() {}
        }) {

      var error =
          assertThrows(IOException.class, () -> new ReportWriter().writeJson(report, output));

      assertEquals("write failed", error.getMessage());
    }
  }

  private static final class TrackingWriter extends StringWriter {
    private boolean closed;

    @Override
    public void close() {
      closed = true;
    }
  }
}
