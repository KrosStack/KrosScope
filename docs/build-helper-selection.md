# Convention plugin helper selection

A convention plugin often moves its work into helper functions. The static build reader follows such a call and
reads the helper's body as if it were written at the call ("inlining"), so that the plugins and settings the helper
applies count for the module. This page states when a call is followed and when it is reported as not followed.

The reader works on Kotlin syntax trees of one source set. It has no compiler resolution: it knows the caller's
lexical owner and file, imports and their aliases, declaration visibility and the source class hierarchy. It does
not know the members of types that come from dependencies. Candidate collection and argument binding determine
whether a source helper is followed. Ambiguous or unbindable source helpers are recorded in `notInlined`, and a
diagnostic names the unread helper. A call that is not followed stays in the outline as an ordinary call and is
read by its name, so a build DSL call such as `apply("...")` still counts when a source function of the same name
keeps it from being followed.

## Argument binding

A call is followed only after every argument is bound to a parameter of the chosen declaration and every required
parameter is supplied. Binding covers positional and named arguments, their order and duplicates, varargs and
spreads, trailing lambdas, written defaults, and defaults inherited from an overridden declaration. A named
optional argument never supplies another, required parameter. A parameter left to its default has no value in the
followed body. An override inherits the defaults of every declaration of its name in a supertype that has the
same number of parameters and type parameters and likewise has or lacks a receiver; parameter types are not
compared, so an override is never removed for a default it may inherit.

## Helper calls

The same rule applies in plugin bodies and inside lambdas at every depth, including dependency configuration
lambdas. The reader does not establish receiver types or Kotlin scoping precedence to choose among namesakes.

1. Candidates include every function and potentially callable property of the written name in the sources read,
   in every file and package: members, constructor properties, top-level declarations, extensions, and declarations
   in classes, objects, companions, superclasses and their companions. Nesting, imports and receivers do not hide
   candidates. Local declarations visible at the call count too. Nonprivate declarations count regardless of
   visibility modifiers other than `private`; private declarations count only through their own file or enclosing
   classes, with the same restriction on private containing declarations.
   A private primary or secondary constructor counts only inside its own class; its containing class follows
   the same visibility rule. Protected and internal constructors count like other nonprivate declarations.
2. An import alias adds the declarations of the imported name under the alias, alongside declarations of the written
   name. An explicit import that names nothing in the sources brings in a declaration from outside them: alone it
   leaves the call external, and beside a source candidate it leaves the call not followed. An import of a source
   declaration the call cannot reach leaves the call not followed. Imports never give one candidate precedence over
   another.
3. A candidate is removed only when binding proves it impossible: an unknown named argument, too many positional
   arguments, a missing required parameter, a nonempty explicit type-argument list of a different length from the
   declaration's type parameters, or a property whose declared type is visibly noncallable. Argument expression
   types never remove candidates. Callable properties with known parameter lists undergo the same binding checks.
4. Exactly one candidate must remain, and it must be a function with a source body. A callable property, a
   constructor and anything declared inside a function body (a local function, a member of a local class) are
   never followed. An override and its overridden declaration are two candidates;
   neither replaces the other. Overloads are distinguished only by what binding can prove.
5. When no candidate remains, no source declaration can take the call: it is a call of something outside the
   sources and is read as such. This covers a name without reachable candidates and a call that binding removes
   from every candidate, such as `apply(plugin = "...")` beside source functions named `apply`. When two or more
   candidates remain, or the one that remains cannot be followed, the call is recorded in `notInlined`. The
   unreadable-supertype rule below still applies.

Unqualified calls, calls through `this` or `it`, and calls through an immutable alias of the plugin instance use
this rule. Other qualified expressions retain the qualified-call restriction: a source helper on an arbitrary
instance is left unread. Its source candidates follow the same visibility rule. Mutable aliases and shadowing
parameters do not establish the plugin instance.

## Unreadable supertypes

When a class has a superclass or an interface whose members the reader cannot read, a call whose name the class
declares could also reach an inherited member. Such a call, unqualified or through `this` or an alias of the
instance, is not followed. `org.gradle.api.Plugin` is the one exception, because its only member is `apply`. A
top-level helper stays eligible when the class declares no member of that name.

## The plugin entry point

The entry point is the function with the single, non-vararg parameter of `Plugin<T>.apply`, without an extension
receiver or type parameters, whose parameter type equals the plugin's target type after type aliases are expanded
and nullable or parenthesized wrappers are reduced to their inner type. A generic type alias is not expanded: two
uses are the same type when they name the same alias with the same type arguments. Among overloads only one matching
override is selected; a single matching declaration without `override` is accepted. A missing or ambiguous entry
point yields an empty body and `apply` in `notInlined`, and the build reader reports the unknown entry point.

## Limits

- A member of a dependency type that has the same name as a source helper cannot be seen. Inside a lambda whose
  receiver is such a type, a helper with a unique name in the sources is followed although Kotlin would call the
  dependency's member.
- Everything a followed helper contributes keeps the heuristic evidence level of convention plugins in the build
  model.
