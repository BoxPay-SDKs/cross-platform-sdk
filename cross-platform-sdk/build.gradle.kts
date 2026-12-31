import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

val sdkVersion = "1.0.5-beta1"
val affirmSdk = "com.affirm:affirm-android-sdk:2.0.36"

plugins {
    kotlin("multiplatform")
    id("com.android.library")
    kotlin("native.cocoapods")
    id("maven-publish")
    alias(libs.plugins.kotlin.serialization)
    id("org.jetbrains.compose") version "1.8.2"             // ✅ CMP
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.codingfeline.buildkonfig") version "0.15.2"
    id("org.jetbrains.kotlinx.kover")
}

kover {
    reports {
        filters {
            excludes {
                classes("com.crossplatform.sdk.fakes.*")
            }
        }
    }
}


kotlin {
    jvmToolchain(17)
    androidTarget {
        publishAllLibraryVariants()
    }

    val xcf = XCFramework("cross-platform-sdk")

    iosArm64 {
        binaries.framework {
            baseName = "cross-platform-sdk"
            freeCompilerArgs += listOf(
                "-Xbinary=bundleId=com.boxpay.crossplatformsdk",
                "-Xg0",
                "-Xadd-light-debug=disable"
            )
            linkerOpts += listOf(
                "-dead_strip",
                "-Wl,-x",
                "-framework", "CoreNFC",  // NFC card scan
                "-framework", "PassKit"
            )
            xcf.add(this)
        }
    }

    iosSimulatorArm64 {
        binaries.framework {
            baseName = "cross-platform-sdk"
            freeCompilerArgs += listOf(
                "-Xbinary=bundleId=com.boxpay.crossplatformsdk",
                "-Xg0",
                "-Xadd-light-debug=disable"
            )
            linkerOpts += listOf("-dead_strip", "-Wl,-x", "-framework", "CoreNFC", "-framework", "PassKit")
            xcf.add(this)
        }
    }

    iosX64 {
        binaries.framework {
            baseName = "cross-platform-sdk"
            freeCompilerArgs += listOf(
                "-Xbinary=bundleId=com.boxpay.crossplatformsdk",
                "-Xg0",
                "-Xadd-light-debug=disable"
            )
            linkerOpts += listOf("-dead_strip", "-Wl,-x", "-framework", "CoreNFC", "-framework", "PassKit")
            xcf.add(this)
        }
    }

    cocoapods {
        version = sdkVersion
        summary = "BoxPayBridge Shared SDK"
        homepage = "https://developers.boxpay.tech/"
        ios.deploymentTarget = "15.0" // ⬅️ changed from 14.1 — docs state minimum iOS 15.0 for Revolut Pay
        framework {
            baseName = "cross-platform-sdk"
            isStatic = true
        }
        // CoreNFC is not auto-linked by Xcode — must be declared explicitly so the
        // generated Podspec adds it to the host app's linked frameworks.
        extraSpecAttributes["frameworks"] = "['CoreNFC', 'PassKit']"
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                // Ktor
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.kotlinx.json)

                // Kotlinx
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)

                // Compose
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation(compose.components.resources)

                // Navigation
                implementation("org.jetbrains.androidx.navigation:navigation-compose:2.8.0-alpha13")

                // ✅ Koin
                implementation(libs.koin.core)
                implementation(libs.koin.compose)
                implementation(libs.koin.compose.viewmodel)
                implementation(compose.animation)

                implementation("io.github.alexzhirkevich:compottie:2.0.0") {
                    exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-slf4j")
                }
                implementation("media.kamel:kamel-image:0.9.5")
                implementation("com.russhwolf:multiplatform-settings:1.3.0")
            }
        }
        val androidMain by getting {
            dependencies {
                implementation(libs.ktor.client.android)
                implementation(libs.androidx.activity.compose)
                implementation(libs.koin.android)
                implementation("androidx.lifecycle:lifecycle-process:2.8.7")
                implementation("com.google.pay.button:compose-pay-button:1.2.0")
                implementation("com.google.android.gms:play-services-wallet:20.0.0")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
                implementation("com.revolut.payments:revolutpay:3.2.1") {
                    exclude(group = "com.squareup.okhttp3", module = "logging-interceptor")
                }
                // Optional: compileOnly keeps Affirm out of the published dependencies. Merchants who
                // want it add it to their own app (see affirm/README.md); AffirmSupport checks for it.
                compileOnly(affirmSdk) {
                    exclude(group = "org.jetbrains.kotlin", module = "kotlin-android-extensions-runtime")
                }
                implementation("com.google.android.gms:play-services-auth:21.2.0") // ✅ Android-only
                implementation("androidx.camera:camera-camera2:1.4.2")
                implementation("androidx.camera:camera-lifecycle:1.4.2")
                implementation("androidx.camera:camera-view:1.4.2")

                implementation("com.google.mlkit:text-recognition:16.0.1")

                implementation("androidx.activity:activity-compose:1.13.0")
                implementation("com.nimbusds:nimbus-jose-jwt:9.37.3")
                // Reads the PIX code out of its QR. Stay on 3.3.x: 3.4+ needs Android 7 (API 24), minSdk is 23
                implementation("com.google.zxing:core:3.3.3")
            }
        }
        val iosMain by creating {
            dependsOn(commonMain)
            dependencies {
                implementation(libs.ktor.client.darwin)
                implementation("dev.whyoleg.cryptography:cryptography-provider-apple:0.3.1")
                implementation("androidx.performance:performance-annotation:1.0.0-alpha01")
            }
        }
        val iosArm64Main by getting {
            dependsOn(iosMain)
        }
        val iosSimulatorArm64Main by getting { dependsOn(iosMain) }
        val iosX64Main by getting { dependsOn(iosMain) }

        val commonTest by getting {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.turbine)
                implementation(libs.koin.core)
            }
        }
        val androidUnitTest by getting {
            dependencies {
                implementation(libs.junit)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.turbine)
                implementation(libs.mockk)

                implementation(libs.robolectric)
                implementation(libs.androidx.core.testing)

                implementation(libs.androidx.ui.test.junit4)
                implementation(libs.androidx.ui.test.manifest)

                implementation(affirmSdk) {
                    exclude(group = "org.jetbrains.kotlin", module = "kotlin-android-extensions-runtime")
                }
            }
        }
        val iosTest by creating {
            dependsOn(commonTest)
        }
        val iosArm64Test by getting {
            dependsOn(iosTest)
        }
        val iosSimulatorArm64Test by getting {
            dependsOn(iosTest)
        }
    }
}

android {
    namespace = "com.crossplatform.sdk"
    compileSdk = 36
    buildFeatures.buildConfig  = true
    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

buildkonfig {
    packageName = "com.crossplatform.sdk"

    defaultConfigs {
        buildConfigField(
            com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING,
            "SDK_VERSION",
            sdkVersion
        )
        buildConfigField(com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING, "PROD_API_URL", "https://apis.boxpay.in/")
        buildConfigField(com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING, "TEST_API_URL", "https://test-apis.boxpay.tech/")
        buildConfigField(com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING, "ROUTE", "v0/checkout/sessions/")
    }
}

allprojects {
    repositories {
        google()
        mavenCentral()
    }
}


// ✅ Publishing block

afterEvaluate {
    publishing {
        publications {
            create<MavenPublication>("release") {
                groupId = "com.github.BoxPay-SDKs"
                artifactId = "BoxPayBridge"
                version = sdkVersion

                val androidComponent = components.findByName("release")
                if (androidComponent != null) {
                    from(androidComponent)
                }
            }
        }
    }
}