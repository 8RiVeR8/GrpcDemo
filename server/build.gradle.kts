
plugins {
    alias(libs.plugins.serverJvm)
    id("application")
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass.set("com.example.server.ServerKt")
}

dependencies {
    implementation(project(":proto"))

    implementation("io.grpc:grpc-netty-shaded:1.70.0")
    implementation("io.grpc:grpc-protobuf:1.70.0")
    implementation("io.grpc:grpc-stub:1.70.0")
}