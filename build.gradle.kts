import xyz.jpenilla.runpaper.task.RunServer

plugins {
	java
	id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "org.renwixx"
version = findProperty("pluginVersion")?.toString() ?: "1.2.1"

java {
	toolchain {
		languageVersion.set(JavaLanguageVersion.of(17))
	}
}

repositories {
	mavenCentral()
	maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
	// Keep plugin.yml api-version at '1.17' while compiling against 1.17.1 so Paper's Commodore
	// rewrites InventoryView invokevirtual calls to invokeinterface on 1.21+ servers.
	compileOnly("io.papermc.paper:paper-api:1.17.1-R0.1-SNAPSHOT")

	testImplementation("io.papermc.paper:paper-api:1.17.1-R0.1-SNAPSHOT")
	testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
	testImplementation("org.mockito:mockito-core:5.15.2")
	testImplementation("org.mockito:mockito-junit-jupiter:5.15.2")
	testImplementation("org.assertj:assertj-core:3.27.3")
}

tasks.withType<JavaCompile>().configureEach {
	options.encoding = "UTF-8"
	options.release.set(16)
}

tasks.processResources {
	val props = mapOf("version" to project.version.toString())
	inputs.properties(props)
	filesMatching("plugin.yml") {
		expand(props)
	}
}

tasks.test {
	useJUnitPlatform()
	jvmArgs("-XX:+IgnoreUnrecognizedVMOptions", "-XX:+EnableDynamicAgentLoading")
}

tasks.named<RunServer>("runServer") {
	minecraftVersion("1.21.4")
	runDirectory.set(layout.projectDirectory.dir("run/1.21.4"))
	javaLauncher.set(javaToolchains.launcherFor {
		languageVersion.set(JavaLanguageVersion.of(21))
	})
}

fun registerRunServer(name: String, mcVersion: String, javaVersion: Int) {
	tasks.register<RunServer>(name) {
		group = "run paper"
		description = "Run a Paper $mcVersion test server with this plugin."
		minecraftVersion(mcVersion)
		runDirectory.set(layout.projectDirectory.dir("run/$mcVersion"))
		pluginJars.from(tasks.jar)
		javaLauncher.set(javaToolchains.launcherFor {
			languageVersion.set(JavaLanguageVersion.of(javaVersion))
		})
	}
}

registerRunServer("runServer117", "1.17.1", 17)
registerRunServer("runServer120", "1.20.4", 17)
registerRunServer("runServer121", "1.21.4", 21)
registerRunServer("runServer263", "26.3", 25)
