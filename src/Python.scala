package coursier.toolindex

object Python:
  private val catalog =
    "https://raw.githubusercontent.com/astral-sh/uv/main/crates/uv-python-managed/download-metadata.json"

  def archives(fetch: String => String): Seq[Archive] =
    ujson.read(fetch(catalog)).obj.valuesIterator.map { d =>
      val arch = d("arch")
      val cpu  = Archive.cpu(arch("family").str) + arch("variant").strOpt.fold("")(v => s"_$v")
      val os   = (d("os").str, d("libc").str) match
        case ("linux", "gnu" | "gnueabihf") => "linux"
        case ("linux", libc)                => s"linux-$libc"
        case (other, _)                     => other
      val name    = d("name").str + d("variant").strOpt.fold("")(v => "-" + v.replace('+', '-'))
      val version = Seq("major", "minor", "patch").map(k => d(k).num.toInt).mkString(".") +
        d("prerelease").strOpt.getOrElse("")
      val sha256 = d.obj.get("sha256").filterNot(_ == ujson.Null).map(_.str)
      Archive(s"$os-$cpu", name, version, d("url").str, sha256)
    }.toVector
