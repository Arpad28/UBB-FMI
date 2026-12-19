plugins {
    java
    application
    id("org.openjfx.javafxplugin") version "0.1.0"
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

javafx {
    version = "21"
    modules("javafx.controls", "javafx.fxml")
}

application {
    mainModule.set("socialnetwork")
    mainClass.set("gui.StartApplication")
}

tasks.compileTestJava {
    modularity.inferModulePath.set(false)
}

tasks.test {
    useJUnitPlatform()
    modularity.inferModulePath.set(false)
    testLogging {
        events("passed", "skipped", "failed")
    }
}
dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.mockito:mockito-core:5.14.2")
    testImplementation("org.mockito:mockito-junit-jupiter:5.14.2")
    implementation("org.postgresql:postgresql:42.7.7")
}