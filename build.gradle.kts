import java.security.MessageDigest

plugins {
    java
}

group = "dev.warseals"
version = "1.1.2"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    filesMatching("plugin.yml") { expand("version" to project.version) }
}

// Zips the resource pack and prints its SHA-1 for config.yml
val resourcePackZip by tasks.registering(Zip::class) {
    from("resourcepack")
    archiveFileName.set("Warseals-ResourcePack.zip")
    destinationDirectory.set(layout.buildDirectory.dir("resourcepack"))
    doLast {
        val file = archiveFile.get().asFile
        val digest = MessageDigest.getInstance("SHA-1").digest(file.readBytes())
        println("Resource pack: ${file.absolutePath}")
        println("SHA-1: " + digest.joinToString("") { "%02x".format(it) })
    }
}

tasks.build { dependsOn(resourcePackZip) }

// The plugin carries its own resource pack so it can serve it on LAN servers.
tasks.processResources { from(resourcePackZip) }
