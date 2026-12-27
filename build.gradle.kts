plugins {
	java
	id("com.gradleup.shadow") version "9.6.1"
}

group = "org.renwixx"
version = "1.1"

java {
	toolchain {
		languageVersion.set(JavaLanguageVersion.of(17))
	}
}

repositories {
	mavenCentral()
	maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
	maven("https://oss.sonatype.org/content/groups/public/")
}

dependencies {
	compileOnly("org.spigotmc:spigot-api:1.21.4-R0.1-SNAPSHOT")
	implementation("net.kyori:adventure-api:4.17.0")
	implementation("net.kyori:adventure-platform-bukkit:4.3.2")

	testImplementation("org.spigotmc:spigot-api:1.21.4-R0.1-SNAPSHOT")
	testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
	testImplementation("org.mockito:mockito-core:5.15.2")
	testImplementation("org.mockito:mockito-junit-jupiter:5.15.2")
	testImplementation("org.assertj:assertj-core:3.27.3")
}

tasks.withType<JavaCompile>().configureEach {
	options.encoding = "UTF-8"
}

tasks.test {
	useJUnitPlatform()
	jvmArgs("-XX:+IgnoreUnrecognizedVMOptions", "-XX:+EnableDynamicAgentLoading")
}

tasks.jar {
	archiveClassifier.set("original")
}

tasks.shadowJar {
	archiveClassifier.set("")
	relocate("net.kyori", "org.renwixx.stopwatch.libs.kyori")
}

tasks.assemble {
	dependsOn(tasks.shadowJar)
}
