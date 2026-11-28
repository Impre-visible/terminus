package dev.chevrier.terminus.gtfs

import dev.chevrier.terminus.shared.network.Source
import java.io.File
import kotlin.system.exitProcess

private const val USAGE = """Usage : ./gradlew :tools:gtfs:run --args="--zip gtfs.zip --id fr-lyon-tcl --name TCL --city Lyon --country FR --license ODbL-1.0 --attribution 'SYTRAL Mobilités' --url https://... --out data/networks/fr-lyon-tcl.json [--modes metro,tram,bus]""""

fun main(args: Array<String>) {
    val opts = args.toList().chunked(2).associate { (k, v) -> k.removePrefix("--") to v }
    fun need(k: String) = opts[k] ?: run { System.err.println("Option --$k manquante.\n$USAGE"); exitProcess(2) }

    val info = NetworkInfo(
        id = need("id"),
        name = need("name"),
        city = need("city"),
        country = need("country"),
        source = Source(url = need("url"), license = need("license"), attribution = need("attribution")),
    )
    val modes = opts["modes"]?.split(',')?.map { it.trim() }?.toSet()
    val network = GtfsConverter(File(need("zip"))).convert(info, modes)
    val out = File(need("out"))
    out.parentFile?.mkdirs()
    out.writeText(network.toJson())
    val byMode = network.lines.groupingBy { it.mode }.eachCount()
    println("${network.id} : ${network.lines.size} lignes $byMode, ${network.stops.size} arrêts, ${out.length() / 1024} Ko -> $out")
}
