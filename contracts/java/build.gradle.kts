plugins {
    `java-library`
}

group = "com.nexuspay"
version = "0.1.0"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(25) }
    withSourcesJar()
}

repositories { mavenCentral() }

// xjc runs from its own configuration so it never leaks onto the runtime classpath.
val xjc: Configuration by configurations.creating

dependencies {
    api(libs.jaxb.api)
    runtimeOnly(libs.jaxb.runtime)
    xjc(libs.jaxb.xjc)
    xjc(libs.jaxb.runtime)

    testImplementation(platform(libs.junit.bom))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// ../xsd and ../samples are the shared contract files (contracts/xsd, contracts/samples).
val xsdDir = layout.projectDirectory.dir("../xsd")
val samplesDir = layout.projectDirectory.dir("../samples")
val generatedDir = layout.buildDirectory.dir("generated/sources/xjc/java/main")

// One xjc run per XSD: the inbound and outbound profiles of a message share a namespace,
// so each gets its own package, e.g. pacs.008.001.13_Nexus_inbound.xsd ->
// com.nexuspay.contracts.iso.pacs008.inbound
val xsdFiles = xsdDir.asFileTree.matching { include("*_Nexus_*.xsd") }.files.sortedBy { it.name }
val xjcTasks = xsdFiles.map { xsd ->
    val (msg, direction) = Regex("""(\w+)\.(\d{3})\.\d{3}\.\d{2}_Nexus_(inbound|outbound)\.xsd""")
        .matchEntire(xsd.name)!!.destructured.let { (area, num, dir) -> "$area$num" to dir }
    val pkg = "com.nexuspay.contracts.iso.$msg.$direction"
    tasks.register<JavaExec>("xjc_${msg}_$direction") {
        group = "build"
        description = "Generates JAXB classes for ${xsd.name}"
        classpath = xjc
        mainClass = "com.sun.tools.xjc.XJCFacade"
        inputs.file(xsd)
        outputs.dir(generatedDir.map { it.dir(pkg.replace('.', '/')) })
        args("-quiet", "-encoding", "UTF-8", "-no-header",
             "-p", pkg, "-d", generatedDir.get().asFile.absolutePath, xsd.absolutePath)
        doFirst { generatedDir.get().asFile.mkdirs() }
    }
}
val generateJaxb by tasks.registering {
    group = "build"
    description = "Generates JAXB classes for all Nexus XSDs"
    dependsOn(xjcTasks)
}

sourceSets.main { java.srcDir(generatedDir) }
tasks.compileJava { dependsOn(generateJaxb) }
tasks.named("sourcesJar") { dependsOn(generateJaxb) }

// The XSDs ship inside the jar so services validate with XsdValidator.load() and no file paths.
tasks.processResources {
    from(xsdDir) { into("nexus/xsd") }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all,-serial,-processing"))
}

tasks.test {
    useJUnitPlatform()
    systemProperty("nexus.samples", samplesDir.asFile.absolutePath)
}
