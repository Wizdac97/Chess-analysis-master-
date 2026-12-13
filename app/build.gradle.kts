import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

abstract class PrepareStockfishEngineTask : DefaultTask() {

    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val enginesDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Input
    @get:Optional
    abstract val strictStockfish: Property<Boolean>

    private val supportedAbis = setOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

    @TaskAction
    fun prepare() {
        val outRoot = outputDir.get().asFile
        if (outRoot.exists()) {
            outRoot.deleteRecursively()
        }
        outRoot.mkdirs()

        val sourceRoot = enginesDir.orNull?.asFile
        if (sourceRoot == null || !sourceRoot.exists()) {
            val msg = "Stockfish engines directory not found at root/engines. Drop stockfish-android-*.tar.gz into engines/."
            if (strictStockfish.getOrElse(false)) {
                throw GradleException(msg)
            }
            logger.warn("$msg APK will build without bundled Stockfish.")
            return
        }

        val candidates = sourceRoot.walkTopDown()
            .filter { it.isFile }
            .filter { file ->
                val rel = file.relativeTo(sourceRoot).invariantSeparatorsPath
                !rel.startsWith(".staged/") && !rel.startsWith("tmp/")
            }
            .filter { file ->
                val lower = file.name.lowercase()
                !lower.endsWith(".md") && !lower.endsWith(".txt") && lower != ".ds_store"
            }
            .sortedBy { it.absolutePath }
            .toList()

        val stagedAbis = mutableListOf<String>()

        for (file in candidates) {
            val lower = file.name.lowercase()
            val explicitAbi = file.parentFile
                ?.takeIf { it != sourceRoot }
                ?.name
                ?.takeIf { it in supportedAbis }

            when {
                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                    BufferedInputStream(FileInputStream(file), 65536).use { raw ->
                        GZIPInputStream(raw, 65536).use { gz ->
                            extractTarStream(gz, explicitAbi, outRoot, stagedAbis)
                        }
                    }
                }
                lower.endsWith(".tar") -> {
                    BufferedInputStream(FileInputStream(file), 65536).use { raw ->
                        extractTarStream(raw, explicitAbi, outRoot, stagedAbis)
                    }
                }
                lower.endsWith(".zip") -> {
                    BufferedInputStream(FileInputStream(file), 65536).use { raw ->
                        ZipInputStream(raw).use { zip ->
                            extractZipStream(zip, explicitAbi, outRoot, stagedAbis)
                        }
                    }
                }
                else -> {
                    BufferedInputStream(FileInputStream(file), 65536).use { raw ->
                        stageIfValidElf(
                            entryName = file.name,
                            input = raw,
                            expectedSize = file.length(),
                            explicitAbi = explicitAbi,
                            outRoot = outRoot,
                            stagedAbis = stagedAbis
                        )
                    }
                }
            }
        }

        if (stagedAbis.isEmpty()) {
            val msg = "No Stockfish ELF executable was found in ${sourceRoot.absolutePath}. " +
                "Drop stockfish-android-arm64-universal.tar.gz (or raw binary) into engines/ to bundle it."
            if (strictStockfish.getOrElse(false)) {
                throw GradleException(msg)
            }
            logger.warn(msg)
        } else {
            logger.lifecycle("Packaged local Stockfish engine for ABIs: ${stagedAbis.distinct().joinToString(", ")}")
        }
    }

    private fun extractTarStream(
        input: InputStream,
        explicitAbi: String?,
        outRoot: File,
        stagedAbis: MutableList<String>
    ) {
        val header = ByteArray(512)
        var pendingLongName: String? = null

        while (true) {
            val read = readFully(input, header, 512)
            if (read < 512 || header.all { it == 0.toByte() }) {
                break
            }

            val rawName = extractNullTerminatedAscii(header, 0, 100)
            val prefix = extractNullTerminatedAscii(header, 345, 155)
            val entryName = pendingLongName ?: if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
            pendingLongName = null

            val size = parseTarSize(header, 124, 12)
            val typeFlag = header[156].toInt().toChar()
            val padding = ((512L - (size % 512L)) % 512L)

            when (typeFlag) {
                'L' -> {
                    // GNU tar long filename metadata block
                    val nameBytes = ByteArray(size.toInt().coerceAtMost(4096))
                    val actual = readFully(input, nameBytes, nameBytes.size)
                    val remaining = size - actual + padding
                    if (remaining > 0) skipFully(input, remaining)
                    pendingLongName = String(nameBytes, 0, actual, Charsets.UTF_8).trimEnd('\u0000', '\n')
                }
                '0', '\u0000' -> {
                    if (size >= 100_000L && !isIgnoredSourceOrDoc(entryName)) {
                        val consumed = stageIfValidElf(
                            entryName = entryName,
                            input = input,
                            expectedSize = size,
                            explicitAbi = explicitAbi,
                            outRoot = outRoot,
                            stagedAbis = stagedAbis
                        )
                        val remaining = size - consumed + padding
                        if (remaining > 0) skipFully(input, remaining)
                    } else {
                        skipFully(input, size + padding)
                    }
                }
                else -> {
                    if (size + padding > 0) {
                        skipFully(input, size + padding)
                    }
                }
            }
        }
    }

    private fun extractZipStream(
        zip: ZipInputStream,
        explicitAbi: String?,
        outRoot: File,
        stagedAbis: MutableList<String>
    ) {
        while (true) {
            val entry = zip.nextEntry ?: break
            if (!entry.isDirectory && !isIgnoredSourceOrDoc(entry.name)) {
                stageIfValidElf(
                    entryName = entry.name,
                    input = zip,
                    expectedSize = entry.size,
                    explicitAbi = explicitAbi,
                    outRoot = outRoot,
                    stagedAbis = stagedAbis
                )
            }
            zip.closeEntry()
        }
    }

    private fun stageIfValidElf(
        entryName: String,
        input: InputStream,
        expectedSize: Long,
        explicitAbi: String?,
        outRoot: File,
        stagedAbis: MutableList<String>
    ): Long {
        val probe = ByteArray(64)
        val probeRead = readFully(input, probe, 64)
        if (probeRead < 20) return probeRead.toLong()

        val isElf = probe[0] == 0x7F.toByte() &&
            probe[1] == 'E'.code.toByte() &&
            probe[2] == 'L'.code.toByte() &&
            probe[3] == 'F'.code.toByte()
        if (!isElf) return probeRead.toLong()

        val eType = (probe[16].toInt() and 0xFF) or ((probe[17].toInt() and 0xFF) shl 8)
        // Accept ET_EXEC (2) or ET_DYN (3, PIE executable)
        if (eType != 2 && eType != 3) return probeRead.toLong()

        val eMachine = (probe[18].toInt() and 0xFF) or ((probe[19].toInt() and 0xFF) shl 8)
        val detectedAbi = when (eMachine) {
            0x00B7 -> "arm64-v8a"
            0x0028 -> "armeabi-v7a"
            0x003E -> "x86_64"
            0x0003 -> "x86"
            else -> explicitAbi
        } ?: return probeRead.toLong()

        if (detectedAbi !in supportedAbis) return probeRead.toLong()

        val abiDir = File(outRoot, detectedAbi).apply { mkdirs() }
        val target = File(abiDir, "libstockfish.so")
        val buffer = ByteArray(65536)
        var totalWritten = 0L

        BufferedOutputStream(FileOutputStream(target), 65536).use { out ->
            out.write(probe, 0, probeRead)
            totalWritten += probeRead
            if (expectedSize > 0) {
                var remaining = expectedSize - probeRead
                while (remaining > 0) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val n = input.read(buffer, 0, toRead)
                    if (n <= 0) break
                    out.write(buffer, 0, n)
                    totalWritten += n
                    remaining -= n
                }
            } else {
                while (true) {
                    val n = input.read(buffer)
                    if (n <= 0) break
                    out.write(buffer, 0, n)
                    totalWritten += n
                }
            }
        }

        if (totalWritten < 100_000L) {
            target.delete()
            return totalWritten
        }

        target.setExecutable(true, false)
        stagedAbis += detectedAbi
        logger.lifecycle("Staged Stockfish binary from '$entryName' -> ${detectedAbi}/libstockfish.so (${totalWritten / (1024 * 1024)} MiB)")
        return totalWritten
    }

    private fun isIgnoredSourceOrDoc(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".cpp") ||
            lower.endsWith(".h") ||
            lower.endsWith(".md") ||
            lower.endsWith(".txt") ||
            lower.endsWith(".sh") ||
            lower.endsWith(".awk") ||
            lower.endsWith("makefile") ||
            lower.contains("/src/") ||
            lower.contains("/wiki/")
    }

    private fun parseTarSize(header: ByteArray, offset: Int, length: Int): Long {
        val first = header[offset].toInt() and 0xFF
        if ((first and 0x80) != 0) {
            var value = 0L
            for (i in 1 until length) {
                value = (value shl 8) or (header[offset + i].toInt() and 0xFF).toLong()
            }
            return value
        }
        val str = extractNullTerminatedAscii(header, offset, length).trim()
        return if (str.isEmpty()) 0L else str.toLongOrNull(8) ?: 0L
    }

    private fun extractNullTerminatedAscii(bytes: ByteArray, offset: Int, length: Int): String {
        var end = offset
        val limit = offset + length
        while (end < limit && bytes[end] != 0.toByte()) {
            end++
        }
        return String(bytes, offset, end - offset, Charsets.UTF_8)
    }

    private fun readFully(input: InputStream, dest: ByteArray, length: Int): Int {
        var offset = 0
        while (offset < length) {
            val n = input.read(dest, offset, length - offset)
            if (n <= 0) break
            offset += n
        }
        return offset
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var remaining = bytes
        val discard = ByteArray(8192)
        while (remaining > 0) {
            val n = input.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
            if (n <= 0) break
            remaining -= n
        }
    }
}

val strictStockfishFlag = providers.gradleProperty("STRICT_STOCKFISH")
    .map { it.equals("true", ignoreCase = true) }
    .orElse(false)

val enableAbiSplits = providers.gradleProperty("ENABLE_ABI_SPLITS")
    .map { it.equals("true", ignoreCase = true) }
    .getOrElse(false)

val signReleaseWithDebug = providers.gradleProperty("SIGN_RELEASE_WITH_DEBUG")
    .map { it.equals("true", ignoreCase = true) }
    .getOrElse(false)

val resolvedVersionCode = providers.gradleProperty("VERSION_CODE")
    .map { it.toIntOrNull() ?: 10108 }
    .getOrElse(10108)

val resolvedVersionName = providers.gradleProperty("VERSION_NAME")
    .orElse("1.1.8")
    .get()

val keystorePath = providers.gradleProperty("KEYSTORE_PATH").orNull
    ?: System.getenv("KEYSTORE_PATH")
val keystorePassword = providers.gradleProperty("KEYSTORE_PASSWORD").orNull
    ?: System.getenv("KEYSTORE_PASSWORD")
val keyAliasValue = providers.gradleProperty("KEY_ALIAS").orNull
    ?: System.getenv("KEY_ALIAS")
val keyPasswordValue = providers.gradleProperty("KEY_PASSWORD").orNull
    ?: System.getenv("KEY_PASSWORD")
val hasReleaseKeystore = !keystorePath.isNullOrBlank() &&
    File(keystorePath).exists() &&
    !keystorePassword.isNullOrBlank() &&
    !keyAliasValue.isNullOrBlank() &&
    !keyPasswordValue.isNullOrBlank()

val prepareStockfishEngine = tasks.register<PrepareStockfishEngineTask>("prepareStockfishEngine") {
    enginesDir.set(rootProject.layout.projectDirectory.dir("engines"))
    outputDir.set(layout.buildDirectory.dir("generated/stockfishJniLibs"))
    strictStockfish.set(strictStockfishFlag)
}

android {
    namespace = "com.offlinechess.review"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.offlinechess.review"
        minSdk = 24
        targetSdk = 36
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
        }
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = File(keystorePath!!)
                storePassword = keystorePassword
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
                // Keep v1 (JAR) alongside v2 + v3 for full compatibility across OEM
                // installers/scanners (e.g., Xiaomi/POCO HyperOS/MIUI) and Android 7-16.
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            when {
                hasReleaseKeystore -> signingConfig = signingConfigs.getByName("release")
                signReleaseWithDebug -> signingConfig = signingConfigs.getByName("debug")
            }
        }
    }

    if (enableAbiSplits) {
        splits {
            abi {
                isEnable = true
                reset()
                include("arm64-v8a", "armeabi-v7a")
                isUniversalApk = true
            }
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.10"
    }

    sourceSets {
        getByName("main").jniLibs.srcDir(prepareStockfishEngine.flatMap { it.outputDir })
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

tasks.named("preBuild") {
    dependsOn(prepareStockfishEngine)
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2022.10.00"))
    implementation("androidx.core:core-ktx:1.8.0")
    implementation("androidx.activity:activity-ktx:1.6.0")
    implementation("androidx.activity:activity-compose:1.5.1")
    implementation("androidx.lifecycle:lifecycle-runtime:2.5.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.5.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
}
