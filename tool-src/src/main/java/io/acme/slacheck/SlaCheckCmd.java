package io.acme.slacheck;

import io.ballerina.cli.BLauncherCmd;
import picocli.CommandLine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;

@CommandLine.Command(
        name = "sla-check",
        description = "Check HTTP endpoint latency against an SLA budget.",
        mixinStandardHelpOptions = true
)
public class SlaCheckCmd implements BLauncherCmd, Callable<Integer> {
    @CommandLine.Parameters(index = "0", description = "File with one endpoint URL per line.")
    private Path endpointsFile;

    @CommandLine.Option(names = {"--max-ms"}, description = "Allowed latency in milliseconds.", defaultValue = "500")
    private long maxMs;

    @CommandLine.Option(names = {"--report"}, description = "Write a JSON report to this file.")
    private Path reportPath;

    private CommandLine parentCmdParser;

    @Override
    public void execute() {
        String[] rawArgs = parentCmdParser.getParseResult().originalArgs().toArray(new String[0]);
        String[] args = rawArgs.length > 0 && getName().equals(rawArgs[0])
                ? Arrays.copyOfRange(rawArgs, 1, rawArgs.length)
                : rawArgs;

        int code = new CommandLine(this).execute(args);
        if (code != 0) {
            Runtime.getRuntime().exit(code);
        }
    }

    @Override
    public Integer call() throws Exception {
        if (!Files.exists(endpointsFile)) {
            System.err.println("endpoints file not found: " + endpointsFile);
            return 2;
        }

        List<Result> results = new ArrayList<>();
        for (String line : Files.readAllLines(endpointsFile, StandardCharsets.UTF_8)) {
            String url = line.trim();
            if (url.isEmpty() || url.startsWith("#")) {
                continue;
            }
            results.add(check(url));
        }

        boolean failed = false;
        for (Result result : results) {
            boolean ok = result.status >= 200 && result.status < 400 && result.latencyMs <= maxMs;
            failed = failed || !ok;
            System.out.printf("%s %s %dms status=%d%n",
                    ok ? "OK " : "BAD", result.url, result.latencyMs, result.status);
        }

        if (reportPath != null) {
            writeReport(results);
        }
        return failed ? 1 : 0;
    }

    private Result check(String url) {
        long start = System.nanoTime();
        try {
            java.net.http.HttpResponse<Void> response = java.net.http.HttpClient.newHttpClient()
                    .send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).GET().build(),
                            java.net.http.HttpResponse.BodyHandlers.discarding());
            return new Result(url, response.statusCode(), elapsedMs(start), null);
        } catch (Exception e) {
            return new Result(url, 0, elapsedMs(start), e.getMessage());
        }
    }

    private long elapsedMs(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }

    private void writeReport(List<Result> results) throws IOException {
        Path absoluteReport = reportPath.toAbsolutePath();
        Path parent = absoluteReport.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        StringBuilder json = new StringBuilder("[\n");
        for (int i = 0; i < results.size(); i++) {
            Result r = results.get(i);
            json.append("  {\"url\":\"").append(escapeJson(r.url)).append("\",")
                    .append("\"status\":").append(r.status).append(",")
                    .append("\"latencyMs\":").append(r.latencyMs).append(",")
                    .append("\"error\":").append(r.error == null ? "null" : "\"" + escapeJson(r.error) + "\"")
                    .append("}");
            json.append(i == results.size() - 1 ? "\n" : ",\n");
        }
        json.append("]\n");
        Files.writeString(absoluteReport, json.toString(), StandardCharsets.UTF_8);
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Override
    public String getName() {
        return "sla-check";
    }

    @Override
    public void printLongDesc(StringBuilder out) {
        out.append("Check HTTP endpoints against a latency budget.");
    }

    @Override
    public void printUsage(StringBuilder out) {
        out.append("bal sla-check <endpoints-file> [--max-ms <ms>] [--report <file>]");
    }

    @Override
    public void setParentCmdParser(CommandLine parentCmdParser) {
        this.parentCmdParser = parentCmdParser;
    }

    private record Result(String url, int status, long latencyMs, String error) {
    }
}