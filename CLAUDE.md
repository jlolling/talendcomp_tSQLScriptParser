# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Talend component tSQLScriptParser: splits a SQL script into single statements for iteration.
User-facing behaviour and parameters are described in `doc/tSQLScriptParser.md` (linked from `README.md`); keep it in step with parameter or behaviour changes.

## Build

```bash
mvn clean install                      # test, assemble component(s), copy them to ${custom_component_folder}
mvn test -Dtest=SomeTest#someMethod   # single test class or method
```

Java 17 (`<release>17</release>`); `cimt-talendcomp-maven-plugin` 5.2.1: the components are assembled in the phase `install`, `mvn package` only builds the jar. `custom_component_folder` is defined in `~/.m2/settings.xml`.

## Structure

- `src/main/java` (`de.jlo.talendcomp.dbtools`): the runtime library. Generated job code calls these classes by fully qualified name.
- `src/main/components/<Name>/`: `<Name>_java.xml` (descriptor), `*.javajet` (code-generation templates), `<Name>_messages.properties` (labels, `LONG_NAME` required) and the icon. A parameter change usually touches all three plus the library.
- Tests: `TestParseSQL` and `TestParserIssues` (the parser: splitting, comments, PL/SQL blocks, bind variables), `TestTemplates` (all templates compile and generate with defaults), `TestTemplatesGenerated` (job code generated from the real templates with mock-talend-javajet, compiled and run with the iteration; add a case here when changing the javajet files).
- Generated at `install`, do not hand-edit: the `<IMPORTS>` block and HEADER `VERSION`/`RELEASE_DATE` in `_java.xml`, and jars in the component folders. Bump the version in `pom.xml`.
