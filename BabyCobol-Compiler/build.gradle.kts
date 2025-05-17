plugins {
    java
    antlr
    application
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}


application {
    mainClass.set("Main")
}

dependencies {
    antlr("org.antlr:antlr4:4.13.1")
    implementation("org.antlr:antlr4-runtime:4.13.1")

    testImplementation(platform("org.junit:junit-bom:5.9.1"))
    testImplementation("org.junit.jupiter:junit-jupiter")
}

tasks.generateGrammarSource {
    arguments.add("-visitor")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed") // Log all test events
        showStandardStreams = true            // Show standard output (System.out)
    }
}

sourceSets["main"].java.srcDirs("src/main/java", "build/generated-src/antlr/main")

tasks.compileJava {
    dependsOn(tasks.generateGrammarSource)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}
