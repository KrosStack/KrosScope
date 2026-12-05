package io.github.krosstack.kscope.semantic.worker.runtime

internal object WindowsRuntimeCheck {
    data class Verdict(val allowed: Boolean, val detail: String)

    // Conservative guard for the VS 2022 17.10 STL mutex change and issue 170; not an upstream ORT version guarantee.
    val MINIMUM_MSVC_VERSION = RuntimeVersion(14, 40, 0, 0)
    const val UNSUPPORTED_RUNTIME_EXIT = 78

    fun inspect(): Verdict {
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            return Verdict(true, "Microsoft C++ runtime check is not applicable on this platform.")
        }
        val home = System.getProperty("java.home")
        val version = try {
            WindowsRuntimeVersion().read(home)
        } catch (_: LinkageError) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        }
        return decide(home, version)
    }

    fun decide(home: String, version: RuntimeVersion?): Verdict = when {
        version == null -> Verdict(
            true,
            "C++ runtime version unresolved for JVM home $home; proceeding without a compatibility verdict.",
        )

        version < MINIMUM_MSVC_VERSION -> Verdict(
            false,
            "JVM home $home uses msvcp140.dll $version; kscope's ONNX Runtime worker requires " +
                "$MINIMUM_MSVC_VERSION or newer. " +
                "Run kscope on a JDK that ships a current runtime; or install the current Microsoft Visual C++ " +
                "redistributable AND remove the old DLL copy from the loader precedence " +
                "(including the JDK bin directory).",
        )

        else -> Verdict(true, "JVM home $home uses compatible msvcp140.dll $version (requires $MINIMUM_MSVC_VERSION).")
    }
}
