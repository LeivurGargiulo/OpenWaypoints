plugins {
    id("net.fabricmc.fabric-loom") version "1.14-SNAPSHOT"
    `maven-publish`
}

group = "dev.leivur"
version = "${property("mod.version")}+${property("deps.minecraft")}"
base.archivesName = "openwaypoints"

repositories {
    mavenCentral()
    maven("https://maven.terraformersmc.com/releases/") {
        content { includeGroupAndSubgroups("com.terraformersmc") }
    }
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    minecraft("com.mojang:minecraft:${property("deps.minecraft")}")
    implementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
    compileOnly("com.terraformersmc:modmenu:${property("deps.modmenu")}")
    runtimeOnly("com.terraformersmc:modmenu:${property("deps.modmenu")}")
    // LeivurUI: shared GUI library. Release jar in libs/, not committed; see README.
    compileOnly(files("libs/leivurui-${property("deps.leivurui")}+${property("deps.minecraft")}.jar"))
    runtimeOnly(files("libs/leivurui-${property("deps.leivurui")}+${property("deps.minecraft")}.jar"))
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

tasks.test {
    useJUnitPlatform()
}

fabricApi {
    configureTests {
        createSourceSet = true
        modId = "openwaypoints-gametest"
        enableClientGameTests = true
        eula = true
        clearRunDirectory = true
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = "openwaypoints"
            from(components["java"])
        }
    }
}
