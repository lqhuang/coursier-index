package coursier.toolindex

import coursier.jvmindex.Parallel

object NodeJS:
  private val official   = "https://nodejs.org/dist"
  private val unofficial = "https://unofficial-builds.nodejs.org/download/release"

  // index.json uses file labels, not archive names. In particular, an OS X package
  // or a Windows installer does not imply that the corresponding archive exists.
  private def target(label: String, musl: Boolean): Option[(String, String)] =
    label.split('-').toList match
      case List("linux", arch, "musl") if musl =>
        Some((s"linux-musl-${Archive.cpu(arch)}", s"linux-$arch-musl.tar.gz"))
      case List("osx", arch, "tar") if !musl =>
        Some((s"darwin-${Archive.cpu(arch)}", s"darwin-$arch.tar.gz"))
      case List("win", arch, "zip") if !musl =>
        Some((s"windows-${Archive.cpu(arch)}", s"win-$arch.zip"))
      case List(os @ ("linux" | "aix" | "sunos"), arch) if !musl =>
        val platform = if os == "sunos" then "solaris" else os
        Some((s"$platform-${Archive.cpu(arch)}", s"$os-$arch.tar.gz"))
      case _ => None

  def archives(fetch: String => String, dir: os.Path): Seq[Archive] =
    val files = if os.isDir(dir) then os.list(dir) else Seq.empty
    val known = (for
      file     <- files if file.ext == "json"
      versions <- ujson.read(os.read(file)).obj.values
      entry    <- versions.obj.values
      hash     <- entry("checksums").obj.get("sha256")
    yield entry("url").str -> hash.str).toMap

    Seq(official, unofficial).flatMap { mirror =>
      val releases = ujson.read(fetch(s"$mirror/index.json")).arr.toVector
      Parallel.map(releases, "node-shasums", 8) { release =>
        val tag       = release("version").str
        val base      = s"$mirror/$tag"
        lazy val sums = fetch(s"$base/SHASUMS256.txt").linesIterator.flatMap { line =>
          line.trim.split("\\s+", 2) match
            case Array(hash, file) => Some(file.stripPrefix("*").stripPrefix("./") -> hash)
            case _                 => None
        }.toMap
        for
          label              <- release("files").arr.toVector
          (platform, suffix) <- target(label.str, mirror == unofficial)
          file = s"node-$tag-$suffix"
          url  = s"$base/$file"
          hash = known.getOrElse(
            url,
            sums.getOrElse(file, sys.error(s"$file missing from $base/SHASUMS256.txt"))
          )
        yield Archive(platform, "node", tag.stripPrefix("v"), url, Some(hash))
      }.flatten
    }
