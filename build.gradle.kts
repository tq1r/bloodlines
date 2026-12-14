plugins {
    java
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

group = "com.bloodlines"
version = "1.1.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Paper 26.3 API (Java 25). Pure Paper API only — no NMS, no reobfJar.
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")

    // Floodgate API — soft-depend. All calls are guarded so the plugin runs
    // fine on Java-only servers. See util/GeyserUtil.java (reflection wrapper).
    // compileOnly("org.geysermc.floodgate:floodgate-api:2.2.4-SNAPSHOT") // soft-dep guarded at runtime

    // Database — shaded into the final jar.
    implementation("com.zaxxer:HikariCP:5.1.0")
    implementation("org.xerial:sqlite-jdbc:3.46.1.0")
    implementation("com.mysql:mysql-connector-j:8.4.0")
}

tasks.withType<JavaCompile> {
    options.release.set(25)
    options.encoding = "UTF-8"
}

tasks.shadowJar {
    archiveClassifier.set("")
    // Keep HikariCP + drivers shaded so the plugin is a single drop-in jar.
    relocate("com.zaxxer.hikari", "com.bloodlines.libs.hikari")
    relocate("org.sqlite", "com.bloodlines.libs.sqlite")
    relocate("com.mysql", "com.bloodlines.libs.mysql")
    mergeServiceFiles()
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
