//> using scala 3.8.1
//> using jvm 21
//> using dep com.lihaoyi::ujson:4.4.3
//> using dep com.lihaoyi::os-lib:0.11.8
//> using dep io.get-coursier:versions_2.13:0.5.1
//> using dep com.softwaremill.sttp.client3::core:3.11.0
//> using file ../jvm-index/src/coursier/jvmindex/Http.scala ../jvm-index/src/coursier/jvmindex/Parallel.scala
//> using test.dep org.scalameta::munit:1.3.6

package coursier.toolindex

import coursier.jvmindex.Http
import coursier.version.Version
import sttp.client3.*

case class Archive(
  platform: String,
  name: String,
  version: String,
  url: String,
  sha256: Option[String]
):
  def key = (platform, name, version)

  def json: ujson.Obj =
    require(url.startsWith("https://"), s"Expected HTTPS archive URL: $url")
    val checksums = ujson.Obj()
    for hash <- sha256 do
      require(hash.matches("[a-fA-F0-9]{64}"), s"Invalid SHA-256 for $url: $hash")
      checksums("sha256") = hash.toLowerCase(java.util.Locale.ROOT)
    ujson.Obj("url" -> url, "checksums" -> checksums)

object Archive:
  def cpu(upstream: String): String = upstream match
    case "x64" | "x86_64"                => "amd64"
    case "i386" | "i686"                 => "x86"
    case "aarch64"                       => "arm64"
    case "armv7" | "armv7a" | "armv7l"   => "arm"
    case "armv6l"                        => "armv6"
    case "powerpc64" | "final_powerpc64" => "ppc64"
    case "powerpc64le"                   => "ppc64le"
    case "sparcv9"                       => "sparc64"
    case other                           => other

object GenerateIndex:
  def main(args: Array[String]): Unit = args.toList match
    case List(tool @ ("nodejs" | "llvm" | "python")) =>
      generate(tool, os.pwd, url => Http.getString(uri"$url"))
    case _ => sys.error("Usage: scala-cli run src -- nodejs|llvm|python (from the repository root)")

  def generate(tool: String, root: os.Path, fetch: String => String): Unit =
    val dir      = root / s"$tool-index" / "indices-v2"
    val archives = tool match
      case "nodejs" => NodeJS.archives(fetch, dir)
      case "llvm"   => LLVM.archives(fetch)
      case "python" => Python.archives(fetch)
    require(archives.nonEmpty, s"Empty $tool index")

    val indices = scala.collection.mutable.SortedMap.empty[String, ujson.Obj]
    for a <- archives.sortBy(a => (a.platform, a.name, Version(a.version), a.version)) do
      val index    = indices.getOrElseUpdate(a.platform, ujson.Obj())
      val versions = index.obj.getOrElseUpdate(a.name, ujson.Obj()).obj
      require(!versions.contains(a.version), s"Conflicting archives for ${a.key}")
      versions(a.version) = a.json

    os.makeDir.all(dir)
    for (platform, index) <- indices do
      os.write.over(dir / s"$platform.json", index.render(indent = 2) + "\n")
    for file <- os.list(dir) if file.ext == "json" && !indices.contains(file.baseName) do
      os.remove(file)
    System.err.println(
      s"Wrote ${archives.size} entries in ${indices.size} platform files under $dir"
    )
