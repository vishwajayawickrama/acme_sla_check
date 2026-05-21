# ACME SLA Check Ballerina CLI Tool

`acme_sla_check` is a sample Ballerina CLI tool package that adds a custom
command to the `bal` executable.

After the tool is packed, pushed to the local Ballerina repository, and pulled
with `bal tool pull`, it can be used as:

```sh
bal sla-check endpoint.txt --max-ms 500 --report target/sla/report.json
```

The command reads an endpoint list, sends HTTP `GET` requests, checks whether
each endpoint responds within the configured latency budget, prints a short
terminal result, and optionally writes a JSON report.

## Prerequisites

- Ballerina Swan Lake `2201.13.3`
- Java `21`
- A POSIX-like shell for the commands below

Check your local versions:

```sh
bal --version
java -version
```

This package is configured for:

```toml
[package]
org = "vishwajayawickrama"
name = "acme_sla_check"
version = "0.1.0"
distribution = "2201.13.3"
```

## Project Structure

```text
.
├── Ballerina.toml
├── BalTool.toml
├── README.md
├── endpoint.txt
├── tool
│   ├── bal-tool.json
│   └── libs
│       └── sla-check-cli.jar
└── tool-src
    └── src
        └── main
            ├── java
            │   └── io/acme/slacheck/SlaCheckCmd.java
            └── resources
                └── META-INF/services/io.ballerina.cli.BLauncherCmd
```

Important files:

- `Ballerina.toml` defines the Ballerina package name, organization, version,
  and distribution.
- `BalTool.toml` tells Ballerina that this package contains a CLI tool.
- `tool/bal-tool.json` is the generated/packaged tool descriptor.
- `tool/libs/sla-check-cli.jar` contains the Java implementation of the CLI
  command.
- `tool-src/src/main/java/io/acme/slacheck/SlaCheckCmd.java` implements the
  custom command.
- `tool-src/src/main/resources/META-INF/services/io.ballerina.cli.BLauncherCmd`
  registers the Java command implementation through Java service loading.

## How Ballerina CLI Tools Work

A Ballerina CLI tool package has two layers:

1. The Ballerina package, which is packed as a `.bala` archive.
2. The tool implementation JAR, which contains a Java class implementing
   `io.ballerina.cli.BLauncherCmd`.

The tool ID is configured in `BalTool.toml`:

```toml
[tool]
id = "sla-check"

[[dependency]]
path = "tool/libs/sla-check-cli.jar"
```

The tool ID becomes the command name:

```sh
bal sla-check
```

The service provider file must contain the fully qualified Java class name:

```text
io.acme.slacheck.SlaCheckCmd
```

That class must implement `BLauncherCmd` and return the same command name from
`getName()`:

```java
@Override
public String getName() {
    return "sla-check";
}
```

## Creating A Ballerina CLI Tool From Scratch

These are the complete steps to create a similar tool.

### 1. Create A Ballerina Package

```sh
bal new acme_sla_check
cd acme_sla_check
```

Update `Ballerina.toml`:

```toml
[package]
org = "your_org"
name = "acme_sla_check"
version = "0.1.0"
distribution = "2201.13.3"

[build-options]
observabilityIncluded = true
```

Use an organization name that is valid for your Ballerina environment.

### 2. Add `BalTool.toml`

Create `BalTool.toml` in the package root:

```toml
[tool]
id = "sla-check"

[[dependency]]
path = "tool/libs/sla-check-cli.jar"
```

`id` is the command name that users will run after installing the tool.

### 3. Create The Java Command Class

Create this directory:

```sh
mkdir -p tool-src/src/main/java/io/acme/slacheck
```

Create `tool-src/src/main/java/io/acme/slacheck/SlaCheckCmd.java`.

The class must:

- Implement `io.ballerina.cli.BLauncherCmd`.
- Implement `execute()`.
- Return the command name from `getName()`.
- Provide help text using `printUsage()` and `printLongDesc()`.
- Use a command parser such as `picocli` if the command accepts arguments.

This repository already contains a complete implementation that:

- Accepts an endpoint file path.
- Accepts `--max-ms`.
- Accepts `--report`.
- Returns exit code `0` when all endpoints pass.
- Returns exit code `1` when at least one endpoint violates the SLA.
- Returns exit code `2` when the endpoint file does not exist.

### 4. Register The Command Class

Create the Java service provider directory:

```sh
mkdir -p tool-src/src/main/resources/META-INF/services
```

Create this file:

```text
tool-src/src/main/resources/META-INF/services/io.ballerina.cli.BLauncherCmd
```

Add the command class name:

```text
io.acme.slacheck.SlaCheckCmd
```

Without this file, Ballerina will not discover the CLI command in the JAR.

### 5. Build The Tool JAR

Create the output directories:

```sh
mkdir -p tool-src/target/classes
mkdir -p tool/libs
```

Set `BALLERINA_HOME` to your Ballerina distribution path. For this project on
macOS, the path is commonly:

```sh
export BALLERINA_HOME=/Library/Ballerina/distributions/ballerina-2201.13.3
```

Compile the Java command:

```sh
javac \
  -cp "$BALLERINA_HOME/bre/lib/ballerina-cli-2201.13.3.jar:$BALLERINA_HOME/bre/lib/picocli-4.0.1.jar" \
  -d tool-src/target/classes \
  tool-src/src/main/java/io/acme/slacheck/SlaCheckCmd.java
```

Copy the service provider file into the class output:

```sh
cp -R tool-src/src/main/resources/* tool-src/target/classes/
```

Package the JAR:

```sh
jar cf tool/libs/sla-check-cli.jar -C tool-src/target/classes .
```

Verify that the JAR contains both the Java classes and service provider file:

```sh
jar tf tool/libs/sla-check-cli.jar
```

You should see entries similar to:

```text
META-INF/services/io.ballerina.cli.BLauncherCmd
io/acme/slacheck/SlaCheckCmd.class
io/acme/slacheck/SlaCheckCmd$Result.class
```

## Packaging The Tool As A BALA

From the package root, run:

```sh
bal pack
```

This creates a Ballerina archive under `target/bala`, for example:

```text
target/bala/vishwajayawickrama-acme_sla_check-java21-0.1.0.bala
```

If `bal pack` fails, check:

- `BalTool.toml` exists in the package root.
- `tool/libs/sla-check-cli.jar` exists.
- The path in `BalTool.toml` matches the JAR location.
- The Java service provider file is inside the JAR.
- The Ballerina distribution in `Ballerina.toml` matches your installed
  distribution.

## Push To The Local Ballerina Repository

Use the local repository when developing and testing a tool before publishing it
to Ballerina Central.

After packing:

```sh
bal push --repository=local
```

This pushes the generated `.bala` to your local Ballerina repository.

You can also push a specific BALA file:

```sh
bal push target/bala/vishwajayawickrama-acme_sla_check-java21-0.1.0.bala --repository=local
```

## Pull And Install The Tool Locally

Install the tool from the local repository:

```sh
bal tool pull sla-check:0.1.0 --repository=local
```

List installed tools:

```sh
bal tool list
```

The tool should appear with ID `sla-check` and version `0.1.0`.

## Use The Tool

Create an endpoint file with one URL per line:

```text
https://ballerina.io
https://central.ballerina.io
```

Blank lines and lines starting with `#` are ignored.

Run the command:

```sh
bal sla-check endpoint.txt
```

Use a custom latency budget:

```sh
bal sla-check endpoint.txt --max-ms 1000
```

Write a JSON report:

```sh
bal sla-check endpoint.txt --max-ms 1000 --report target/sla/report.json
```

Example terminal output:

```text
OK  https://ballerina.io 231ms status=200
BAD https://example.invalid 14ms status=0
```

Example JSON report:

```json
[
  {
    "url": "https://ballerina.io",
    "status": 200,
    "latencyMs": 231,
    "error": null
  }
]
```

## Command Reference

```text
bal sla-check <endpoints-file> [--max-ms <ms>] [--report <file>]
```

Arguments:

- `<endpoints-file>`: File containing one endpoint URL per line.

Options:

- `--max-ms <ms>`: Maximum allowed latency in milliseconds. Defaults to `500`.
- `--report <file>`: Writes a JSON report to the given path.
- `-h`, `--help`: Prints help generated by the command parser.

Exit codes:

- `0`: All checked endpoints returned status `2xx`/`3xx` within the latency
  budget.
- `1`: One or more endpoints failed the status or latency check.
- `2`: The endpoint file was not found.

## Development Workflow

Use this loop while developing:

```sh
# 1. Edit the Java implementation.

# 2. Rebuild the tool JAR.
javac \
  -cp "$BALLERINA_HOME/bre/lib/ballerina-cli-2201.13.3.jar:$BALLERINA_HOME/bre/lib/picocli-4.0.1.jar" \
  -d tool-src/target/classes \
  tool-src/src/main/java/io/acme/slacheck/SlaCheckCmd.java
cp -R tool-src/src/main/resources/* tool-src/target/classes/
jar cf tool/libs/sla-check-cli.jar -C tool-src/target/classes .

# 3. Pack the Ballerina package.
bal pack

# 4. Push the package to the local repository.
bal push --repository=local

# 5. Pull or update the local tool installation.
bal tool pull sla-check:0.1.0 --repository=local

# 6. Test the command.
bal sla-check endpoint.txt --max-ms 500 --report target/sla/report.json
```

If you change the package version in `Ballerina.toml`, use the new version when
pulling the tool:

```sh
bal tool pull sla-check:0.1.1 --repository=local
```

## Updating An Already Installed Tool

For local development, the most reliable flow is:

```sh
bal tool remove sla-check
bal tool pull sla-check:0.1.0 --repository=local
```

If you bump the version, pull the new version explicitly:

```sh
bal tool pull sla-check:0.1.1 --repository=local
```

## Troubleshooting

### `bal sla-check` is not recognized

Run:

```sh
bal tool list
```

If `sla-check` is missing, pull it again:

```sh
bal tool pull sla-check:0.1.0 --repository=local
```

### Tool pulls but does not run

Check that `tool/libs/sla-check-cli.jar` contains:

```text
META-INF/services/io.ballerina.cli.BLauncherCmd
io/acme/slacheck/SlaCheckCmd.class
```

Also check that the service provider file contains:

```text
io.acme.slacheck.SlaCheckCmd
```

### `javac` cannot find `BLauncherCmd` or `picocli`

Confirm that `BALLERINA_HOME` points to the Ballerina distribution directory:

```sh
ls "$BALLERINA_HOME/bre/lib/ballerina-cli-2201.13.3.jar"
ls "$BALLERINA_HOME/bre/lib/picocli-4.0.1.jar"
```

If those files do not exist, update `BALLERINA_HOME` or use the JAR versions
available in your installed Ballerina distribution.

### Local repository still uses old behavior

Rebuild all layers:

```sh
jar cf tool/libs/sla-check-cli.jar -C tool-src/target/classes .
bal pack
bal push --repository=local
bal tool remove sla-check
bal tool pull sla-check:0.1.0 --repository=local
```

If the version did not change, removing and pulling the tool again avoids
confusing old local installations with the newly packed BALA.

## Publishing Beyond Local Development

This README focuses on local repository testing. For public distribution, push
the package to Ballerina Central instead of the local repository:

```sh
bal push
```

Publishing to Ballerina Central requires a valid Central access token and makes
the package publicly available.
