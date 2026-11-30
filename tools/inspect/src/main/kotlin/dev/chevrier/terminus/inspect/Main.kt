package dev.chevrier.terminus.inspect

import dev.chevrier.terminus.shared.RecordingReader
import java.io.File
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    if (args.size != 1) {
        System.err.println("Usage: ./gradlew :tools:inspect:run --args=\"path/to/export.zip|folder\"")
        exitProcess(2)
    }
    val recording = try {
        RecordingReader.read(File(args[0]))
    } catch (e: IllegalArgumentException) {
        System.err.println("Error: ${e.message}")
        exitProcess(1)
    }
    print(Report.render(Report.analyze(recording)))
}
