plugins { kotlin("jvm") }

kotlin { jvmToolchain(17) }
dependencies {
    implementation(project(":core:model"))
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.10.2")
}
tasks.test { useJUnitPlatform() }

/** Phase 1 exit-gate probe: 10k deterministic lives, prints the D10 report. Not a CI gate. */
tasks.register<JavaExec>("d10Harness") {
    group = "verification"
    description = "Runs the 10k-life JVM 80-year D10 harness and prints the report (records, never fails the build)."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("ir.ananas.engine.D10Harness")
    workingDir = rootDir
}
