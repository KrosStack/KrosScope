package io.github.krosstack.kscope.semantic.worker.runtime

internal data class RuntimeVersion(val major: Int, val minor: Int, val build: Int, val revision: Int) :
    Comparable<RuntimeVersion> {
    override fun compareTo(other: RuntimeVersion): Int = compareValuesBy(
        this,
        other,
        RuntimeVersion::major,
        RuntimeVersion::minor,
        RuntimeVersion::build,
        RuntimeVersion::revision,
    )

    override fun toString(): String = "$major.$minor.$build.$revision"
}
