import com.android.build.api.variant.FilterConfiguration
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.FileInputStream
import java.util.Properties

buildscript {
    dependencies {
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.spotless)
}

val abiCodes = mapOf("armeabi-v7a" to 1, "x86" to 2, "x86_64" to 3, "arm64-v8a" to 4)
val appVersionCode = 42167
val appVersionName = "3.0.0"
val updateManifestUrl = providers.gradleProperty("snikket.updateManifestUrl")
    .orElse("https://github.com/iyaso/snikket-android/releases/latest/download/update.json")
    .get()

base {
    archivesName.set("Snikket-$appVersionName")
}

spotless {
    ratchetFrom("2.17.4")
    java {
        target("**/*.java")
        googleJavaFormat().aosp().reflowLongStrings()
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

android {
    namespace = "eu.siacs.conversations"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        applicationId = "org.snikket.android"
        resValue("string", "applicationId", applicationId!!)
        val appName = "Snikket"
        resValue("string", "app_name", appName)
        buildConfigField("String", "APP_NAME", "\"$appName\"")
        buildConfigField("int", "BASE_VERSION_CODE", "$appVersionCode")
        buildConfigField("String", "UPDATE_MANIFEST_URL", "\"$updateManifestUrl\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    splits {
        abi {
            isUniversalApk = true
            isEnable = false
            reset()
            include(*abiCodes.keys.toTypedArray())
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        buildConfig = true
        resValues = true
        compose = true
        dataBinding = true
    }

    flavorDimensions += listOf("mode", "distribution")

    productFlavors {
        create("conversations") {
            dimension = "mode"
            buildConfigField("String", "PRIVACY_POLICY", "\"https://snikket.org/app/privacy/\"")
        }

        create("playstore") {
            dimension = "distribution"
            versionNameSuffix = "+playstore"
            buildConfigField("boolean", "CONTACTS_INTEGRATION", "false")
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "false")
        }

        create("free") {
            dimension = "distribution"
            versionNameSuffix = "+free"
            buildConfigField("boolean", "CONTACTS_INTEGRATION", "true")
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "true")
        }
    }

    sourceSets {
        maybeCreate("conversationsFree").apply {
            java.directories.add("src/conversationsFree/java")
        }
        maybeCreate("conversationsPlaystore").apply {
            java.directories.add("src/conversationsPlaystore/java")
            res.directories.add("src/conversationsPlaystore/res")
        }
    }

    val signingPropsFile = file("signing.properties")
    if (signingPropsFile.exists()) {
        val props = Properties().apply {
            FileInputStream(signingPropsFile).use { load(it) }
        }
        signingConfigs {
            create("release") {
                storeFile = file(props["keystore"] as String)
                storePassword = props["keystore.password"] as String
                keyAlias = props["keystore.alias"] as String
                keyPassword = props["keystore.password"] as String
            }
        }
    }

    buildTypes {
        release {
            isShrinkResources = true
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (signingPropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    packaging {
        resources {
            excludes += listOf(
                "META-INF/BCKEY.DSA",
                "META-INF/BCKEY.SF",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md",
                "META-INF/NOTICE.md"
            )
        }
    }

    lint {
        disable += setOf(
            "MissingTranslation",
            "InvalidPackage",
            "AppCompatResource",
            "AndroidGradlePluginVersion"
        )
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val abiFilter = output.filters.find {
                it.filterType == FilterConfiguration.FilterType.ABI
            }
            val baseAbiVersionCode = abiFilter?.identifier?.let { abiCodes[it] }
            output.versionCode.set(
                if (baseAbiVersionCode != null) {
                    (100 * appVersionCode) + baseAbiVersionCode
                } else {
                    100 * appVersionCode
                }
            )
        }
    }
}

val freeImplementation = configurations.getByName("freeImplementation")
val playstoreImplementation = configurations.getByName("playstoreImplementation")
val conversationsPlaystoreImplementation = configurations.maybeCreate("conversationsPlaystoreImplementation")

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    annotationProcessor(libs.immutables.value)
    implementation(libs.immutables.value.annotations)
    annotationProcessor(project(":libs:annotation-processor"))
    implementation(project(":libs:annotation"))

    // Jetpack Compose & Modern Android
    implementation(platform(libs.compose.bom))
    androidTestImplementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.video)

    // Existing AndroidX & Material
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.concurrent.futures)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.emoji2)
    freeImplementation(libs.androidx.emoji2.bundled)
    implementation(libs.androidx.emoji2.emojipicker)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.heifwriter)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.sharetarget)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.viewpager)
    implementation(libs.androidx.work.runtime)
    implementation(libs.google.material)

    // XMPP, Crypto, Media & Utilities
    implementation(libs.openpgp.api)
    implementation(libs.guava.android)
    implementation(libs.zxing.core)
    implementation(libs.speed.dial)
    implementation(libs.okhttp)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.image.cropper)
    implementation(libs.webrtc.android)
    implementation(libs.transcoder.android)
    implementation(libs.toastcompat)
    implementation("me.leolin:ShortcutBadger:${libs.versions.shortcutBadger.get()}@aar")
    implementation(libs.jemoji)
    implementation(libs.bouncycastle.bcmail)
    implementation(libs.conscrypt.android)
    implementation(libs.hsluv)
    implementation(libs.jxmpp.jid)
    implementation(libs.jxmpp.stringprep.libidn)
    implementation(libs.minidns.client)
    implementation(libs.minidns.dnssec)
    implementation(libs.osmdroid)
    implementation(libs.signal.protocol)

    conversationsPlaystoreImplementation(libs.install.referrer)
    playstoreImplementation(libs.firebase.messaging) {
        exclude(group = "com.google.firebase", module = "firebase-core")
        exclude(group = "com.google.firebase", module = "firebase-analytics")
        exclude(group = "com.google.firebase", module = "firebase-measurement-connector")
    }

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.compose.ui.test.junit4)
}
