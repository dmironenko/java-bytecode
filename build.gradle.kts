plugins {
    id("java")
    id("application")
    id("pmd")
    id("com.diffplug.spotless") version "8.10.2"
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.ow2.asm:asm:9.5")
    implementation("org.ow2.asm:asm-tree:9.5")
    implementation("org.ow2.asm:asm-analysis:9.5")
    implementation("org.ow2.asm:asm-util:9.5")

    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "org.example.Main"
}

tasks.test {
    useJUnitPlatform()
}

val templateSources = listOf(
    "**/org/example/Example.java",
    "**/org/example/example/**",
    "**/org/example/util/**",
    "**/org/example/visitor/**"
)

spotless {
    java {
        targetExclude(templateSources)
        googleJavaFormat()
    }
}

pmd {
    toolVersion = "7.27.0"
}

tasks.withType<Pmd>().configureEach {
    exclude(templateSources)
}
