plugins {
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

dependencies {
    implementation(project(":libs:annotation"))
    annotationProcessor(libs.auto.service)
    api(libs.auto.service.annotations)
    implementation(libs.guava.jre)
}
