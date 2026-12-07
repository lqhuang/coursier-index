# Coursier Index

This repository hosts coursier index generator and bundles common mainstream dev tools for Scala ecosystem.

## Available Toolkits

- JVM (from <https://github.com/coursier/jvm-index>)
- [LLVM](llvm-index/README.md)
- [Node.js](nodejs-index/README.md)
- [Python](python-index/README.md)

## Regenerate an index

The LLVM, Node.js, and Python generators read public release metadata. They write one JSON file per operating system and CPU under each toolkit's `indices-v2/` directory. Reading these files does not require the generator.

From the repository root, initialize the JVM submodule for the shared HTTP helpers and Scala CLI launcher:

```sh
git submodule update --init jvm-index
```

Run the command for the index you want to update:

```sh
./jvm-index/scala-cli.sh run src -- llvm
./jvm-index/scala-cli.sh run src -- nodejs
./jvm-index/scala-cli.sh run src -- python
```

If Scala CLI is on your path, you can use `scala-cli` instead of `./jvm-index/scala-cli.sh`. Run the generator tests with `scala-cli test src`.
