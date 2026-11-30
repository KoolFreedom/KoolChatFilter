import java.text.SimpleDateFormat
import java.util.*

plugins {
    id("java")
    id("net.kyori.blossom") version "2.2.0"
    id("com.gradleup.shadow") version ("9.3.1")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.codemc.io/repository/maven-releases/")
    maven("https://repo.codemc.io/repository/maven-snapshots/")
}

dependencies {
    // Paper API
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")

    implementation("org.xerial:sqlite-jdbc:3.50.3.0")
    compileOnly("org.projectlombok:lombok:1.18.46")
    annotationProcessor("org.projectlombok:lombok:1.18.46")
    implementation("org.reflections:reflections:0.10.2")

    // Metrics
    implementation("org.bstats:bstats-bukkit:3.0.2")
    implementation("org.bstats:bstats-base:3.0.2")
}

val buildPropsFile = layout.projectDirectory.file("src/main/resources/build.properties").asFile
val buildNumberFile = layout.projectDirectory.file("build-number.properties").asFile

fun readBuildNumber(): Int {
    if (!buildNumberFile.exists()) return 1
    return buildNumberFile.readLines()
        .firstOrNull { it.startsWith("buildNumber=") }
        ?.substringAfter("=")
        ?.trim()
        ?.toIntOrNull()
        ?.plus(1)
        ?: 1
}

// These are all computed once at configuration time and captured as plain values.
val buildAuthor: String = (findProperty("buildAuthor") ?: "KoolFreedom").toString()
val buildNumber: Int    = readBuildNumber()
val buildDate: String   = SimpleDateFormat("M/dd/yyyy 'at' h:mm:ss aa zzz").format(Date())
val buildVersion: String = version.toString()

tasks {
    processResources {
        inputs.property("buildAuthor",  buildAuthor)
        inputs.property("buildNumber",  buildNumber)
        inputs.property("buildVersion", buildVersion)
        inputs.property("buildDate",    buildDate)

        filesMatching("build.properties") {
            expand(mapOf(
                "buildAuthor"  to buildAuthor,
                "buildNumber"  to buildNumber,
                "buildVersion" to buildVersion,
                "buildDate"    to buildDate
            ))
        }

        filesMatching("paper-plugin.yml") {
            expand(mapOf("buildVersion" to buildVersion))
        }

        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }

    jar {
        enabled = false
    }

    shadowJar {
        archiveFileName.set("KoolChatFilter.jar")

        mergeServiceFiles()
        relocate("org.bstats", "eu.koolfreedom.libs.bstats")
        relocate("org.reflections", "eu.koolfreedom.libs.reflections")
        relocate("javassist", "eu.koolfreedom.libs.javassist")

        exclude(
            "org/sqlite/native/FreeBSD/**",
            "org/sqlite/native/Linux-Android/**",
            "org/sqlite/native/Linux-Musl/**",
            "org/sqlite/native/Mac/**",
            "org/sqlite/native/Windows/aarch64/**",
            "org/sqlite/native/Windows/armv7/**",
            "org/sqlite/native/Windows/x86/**",
            "org/sqlite/native/Linux/arm/**",
            "org/sqlite/native/Linux/armv6/**",
            "org/sqlite/native/Linux/armv7/**",
            "org/sqlite/native/Linux/ppc64/**",
            "org/sqlite/native/Linux/riscv64/**",
            "org/sqlite/native/Linux/x86/**"
        )

        finalizedBy("incrementBuildNumber")
    }

    build {
        dependsOn(shadowJar)
    }
}

tasks.register("incrementBuildNumber") {
    description = "Writes the incremented build number back to build-number.properties for the next build"

    // Capture everything needed as local vals so the doLast lambda is a pure
    // closure over plain values and never references `project`.
    val outputFile = buildNumberFile
    val nextNumber = buildNumber

    outputs.file(outputFile)

    doLast {
        outputFile.parentFile.mkdirs()
        outputFile.writeText("buildNumber=$nextNumber\n")
    }
}