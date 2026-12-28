dependencies {
    implementation(project(":common:domain"))
    implementation(project(":hendelse:domain"))
    implementation(project(":person:domain"))
    implementation(project(":satser"))
    implementation(project(":vilkår:common"))
    implementation(project(":vilkår:inntekt:domain"))
    implementation(project(":søknad:domain"))
    implementation(rootProject.libs.brevbaker.markup.model)
    implementation(rootProject.libs.brevbaker.markup.dsl)
    implementation(rootProject.libs.commonmark)
    implementation(rootProject.libs.pdfbox)

    testImplementation(project(":test-common"))
}

tasks.named<Jar>("jar") {
    archiveBaseName.set("dokument-domain")
}
