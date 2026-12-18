plugins {
    java
    war
}

group = "com.borrowbuddy"
version = "1.0.0"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

repositories {
    mavenCentral()
}

dependencies {
    providedCompile("jakarta.servlet:jakarta.servlet-api:6.0.0")
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")
    implementation("org.json:json:20240303")

    testImplementation("junit:junit:4.13.2")
}

tasks.war {
    archiveFileName.set("borrow-buddy-backend.war")
}
