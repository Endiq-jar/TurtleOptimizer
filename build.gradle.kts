import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.language.jvm.tasks.ProcessResources
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JvmVendorSpec

plugins {
    id("dev.kikugie.loom-back-compat")
    `maven-publish`
}

// Each Stonecutter project has its own versioned artifact; do not set `group` here.
version = "${sc.properties["mod.version"]}+${sc.current.version}"
base.archivesName.set(sc.properties["mod.archive"])

val targetJava: JavaVersion = if (sc.current.parsed >= "26.1") JavaVersion.VERSION_25 else JavaVersion.VERSION_21
val targetJavaMajor = targetJava.majorVersion.toInt()
val minecraftVersion = sc.current.version

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://api.modrinth.com/maven")
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")

    if (sc.current.parsed >= "26.1") {
        // Yarn mappings are no longer published for 26.x; Loom Back Compat applies Mojang mappings.
        loomx.applyMojangMappings()
    } else {
        mappings("net.fabricmc:yarn:${sc.properties["deps.yarn"]}:v2")
    }

    modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")

    runConfigs.all {
        preferGradleTask = true
        generateRunConfig = true
        runDirectory = rootProject.file("run")
    }
}

java {
    sourceCompatibility = targetJava
    targetCompatibility = targetJava
    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion = JavaLanguageVersion.of(targetJavaMajor)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(targetJavaMajor)
}

val loaderMajorMinor = Regex("\\d+\\.\\d+").find(sc.properties["deps.fabric_loader"])
    ?.value ?: error("Invalid Fabric Loader version")
val resourceProperties = mapOf(
    "id" to sc.properties["mod.id"],
    "name" to sc.properties["mod.name"],
    "version" to sc.properties["mod.version"],
    "minecraft" to sc.properties["mod.mc_compat"],
    "loader" to loaderMajorMinor,
    "java" to ">=$targetJavaMajor",
    "mixin_java" to "JAVA_$targetJavaMajor"
)

tasks.named<ProcessResources>("processResources") {
    inputs.properties(resourceProperties)
    filesMatching("fabric.mod.json") { expand(resourceProperties) }
    filesMatching("*.mixins.json") { expand(resourceProperties) }
}

// Keep the output directory to one installable mod jar per Minecraft version.
tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE"))
}

// This task collects the remapped, installable jar for each Stonecutter version.
tasks.register<Copy>("buildAndCollect") {
    group = "build"
    description = "Builds and collects TurtleOptimizer jars for the configured Minecraft versions."
    dependsOn(tasks.named("build"))
    from(loomx.modJar.flatMap { it.archiveFile })
    into(rootProject.layout.buildDirectory.dir("libs/${sc.properties["mod.version"]}"))
}

// Prediction regression checks remain part of every version's `check` task.
tasks.register<JavaExec>("checkPredictions") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("walksy.optimizer.PredictionsTest")
    enableAssertions = true
}
tasks.named("check") {
    dependsOn("checkPredictions")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            groupId = sc.properties["mod.group"]
            artifactId = sc.properties["mod.archive"]
            from(components["java"])
        }
    }
}
