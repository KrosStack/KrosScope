package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.analyzer.jni.mangling.JniMangler
import kotlin.test.Test
import kotlin.test.assertEquals

class JniManglerTest {
    @Test
    fun `a short name is the class path and the method joined by underscores`() {
        assertEquals(
            "Java_sample_tasktide_nativebridge_Checksum_crc32",
            JniMangler.shortName("sample/tasktide/nativebridge/Checksum", "crc32"),
        )
        assertEquals("Java_Plain_run", JniMangler.shortName("Plain", "run"))
    }

    @Test
    fun `an underscore, a semicolon and a bracket are escaped`() {
        assertEquals("Java_my_1pkg_My_1Class_native_1method", JniMangler.shortName("my_pkg/My_Class", "native_method"))
        assertEquals("_1_2_3", JniMangler.escape("_;["))
    }

    @Test
    fun `a nested class is separated by an escaped dollar sign`() {
        assertEquals("Java_p_Outer_00024Inner_run", JniMangler.shortName("p/Outer\$Inner", "run"))
    }

    @Test
    fun `characters outside ascii letters and digits become four lowercase hex digits`() {
        assertEquals("Java_p_caf_000e9_run", JniMangler.shortName("p/café", "run"))
        assertEquals("_0d83d_0de00", JniMangler.escape("😀"))
        assertEquals("_00020_0002d", JniMangler.escape(" -"))
    }

    @Test
    fun `a long name adds the descriptors of the parameters`() {
        assertEquals("Java_p_C_f__", JniMangler.longName("p/C", "f", emptyList()))
        assertEquals("Java_p_C_f__I", JniMangler.longName("p/C", "f", listOf("I")))
        assertEquals(
            "Java_p_C_f__I_3Ljava_lang_String_2_3B",
            JniMangler.longName("p/C", "f", listOf("I", "[Ljava/lang/String;", "[B")),
        )
    }
}
