package io.github.krosstack.kscope.service.registry

import io.github.krosstack.kscope.engine.CheckoutInspection
import io.github.krosstack.kscope.engine.RegisteredRepository
import io.github.krosstack.kscope.service.registry.RegistrationOutcome.Reason
import java.nio.file.Files
import java.nio.file.Path
import io.github.krosstack.kscope.service.registry.RegistrationRefusals as Refusals

/**
 * Registers repositories with the workspace at [workspace] and unregisters them. A repository is a committed Git work
 * tree outside the workspace; a Git URL is cloned first with the user's Git, by default beside the workspace root.
 * Nothing in the workspace changes, and no build runs.
 */
public class RepositoryRegistration(
    workspace: Path,
    private val registry: RepositoryRegistry = RepositoryRegistry.ofThisMachine(),
    private val git: String = "git",
) {
    private val root: Path = real(workspace)

    /** Registers the checkout at [location], or clones it first when it is a Git URL. */
    public fun add(
        location: String,
        name: String? = null,
        ref: String? = null,
        directory: Path? = null,
    ): RegistrationOutcome = when {
        !registry.isReadable() -> Refusals.unreadable()
        !isUrl(location) -> register(Path.of(location), name, cloned = false)
        else -> cloneAndRegister(location, name, ref, directory)
    }

    /** Unregisters the repository named [name]; its checkout stays on disk. */
    public fun remove(name: String): RegistrationOutcome {
        if (!registry.isReadable()) return Refusals.unreadable()
        val removed = registry.change(root) { current ->
            val match = current.firstOrNull { it.name == name }
            (current - listOfNotNull(match).toSet()) to match
        }
        return removed?.let { RegistrationOutcome.Removed(it.checkout()) } ?: RegistrationOutcome.NotRegistered(name)
    }

    /** The repositories registered with the workspace, and whether each checkout still exists. */
    public fun list(): List<RegisteredState> =
        registry.registered(root).map { RegisteredState(it.checkout(), Files.isDirectory(it.root)) }

    private fun cloneAndRegister(location: String, name: String?, ref: String?, directory: Path?): RegistrationOutcome {
        val names = names()
        val chosen = name ?: names.unique(RepositoryNames.ofLocation(location))
        if (!RepositoryNames.isValid(chosen)) return Refusals.invalidName(chosen)
        val target = (directory ?: root.resolveSibling(chosen)).toAbsolutePath().normalize()
        return refusalBeforeClone(target, chosen, names) ?: cloned(location, ref, chosen, target)
    }

    private fun cloned(location: String, ref: String?, name: String, target: Path): RegistrationOutcome =
        when (val clone = RepositoryClone(git).clone(location, ref, target)) {
            is RepositoryClone.Result.Cloned -> ClonedRegistration(target).use { checkout ->
                checkout.register { register(target, name, cloned = true) }
            }

            is RepositoryClone.Result.Failed -> clone.outcome
        }

    private fun refusalBeforeClone(target: Path, name: String, names: RepositoryNames): RegistrationOutcome? = when {
        overlapsWorkspace(target) -> Refusals.insideWorkspace(target, root)
        names.isTaken(name) && Files.notExists(target) -> Refusals.nameTaken(name)
        else -> null
    }

    private fun overlapsWorkspace(checkout: Path): Boolean = checkout.startsWith(root) || root.startsWith(checkout)

    private fun register(location: Path, name: String?, cloned: Boolean): RegistrationOutcome =
        when (val inspection = CheckoutInspection.of(location, git)) {
            is CheckoutInspection.Committed -> registerCheckout(real(inspection.root), name, cloned)

            is CheckoutInspection.WithoutCommit ->
                Refusals.refused(Reason.WITHOUT_COMMIT, "${inspection.root} has no commit yet.")

            CheckoutInspection.NotARepository ->
                Refusals.refused(Reason.NOT_A_REPOSITORY, "$location is not a Git work tree.")

            is CheckoutInspection.GitUnavailable -> Refusals.refused(Reason.GIT_UNAVAILABLE, inspection.reason)
        }

    private fun registerCheckout(checkout: Path, name: String?, cloned: Boolean): RegistrationOutcome {
        val names = names()
        val chosen = name ?: names.unique(checkout.fileName.toString())
        return when {
            overlapsWorkspace(checkout) -> Refusals.insideWorkspace(checkout, root)

            !RepositoryNames.isValid(chosen) -> Refusals.invalidName(chosen)

            else -> {
                val repository = RegisteredRepository(chosen, checkout)
                registry.change(root) { current -> added(current, repository, cloned) } ?: Refusals.unreadable()
            }
        }
    }

    private fun added(
        current: List<RegisteredRepository>,
        repository: RegisteredRepository,
        cloned: Boolean,
    ): Pair<List<RegisteredRepository>, RegistrationOutcome> {
        val same = current.firstOrNull { real(it.root) == repository.root }
        val taken = current.any { it.name == repository.name } || Files.exists(root.resolve(repository.name))
        return when {
            same != null -> current to RegistrationOutcome.AlreadyRegistered(same.checkout())
            taken -> current to Refusals.nameTaken(repository.name)
            else -> (current + repository) to RegistrationOutcome.Registered(repository.checkout(), cloned)
        }
    }

    private fun names() = RepositoryNames(root, registry.registered(root).map { it.name }.toSet())

    private companion object {
        private val URL = Regex("^[A-Za-z][A-Za-z0-9+.-]*://.+|^[^/\\\\\\s]+@[^:/\\s]+:.+")

        fun isUrl(location: String): Boolean = URL.matches(location)

        fun RegisteredRepository.checkout() = RegisteredCheckout(name, root)

        fun real(path: Path): Path = try {
            path.toAbsolutePath().toRealPath()
        } catch (_: java.io.IOException) {
            path.toAbsolutePath().normalize()
        }
    }
}
