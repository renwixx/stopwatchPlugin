plugins {
	java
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
	maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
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

tasks.test {
	useJUnitPlatform()
	jvmArgs("-XX:+IgnoreUnrecognizedVMOptions", "-XX:+EnableDynamicAgentLoading")
}
