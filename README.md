# Talend component tSQLScriptParser

Splits a SQL script into single statements and iterates over them. The script comes from the component field or from a file. A database component in the iteration (`tDBRow`, `tPostgresqlRow` ...) runs one statement per iteration and takes it from the return value `STATEMENT_SQL`. PL/SQL blocks, comments, text constants and named bind variables are handled.

![Simple job](doc/mysql_example.png)

## Documentation

- [tSQLScriptParser](doc/tSQLScriptParser.md): settings, how the script is split, PL/SQL blocks and dollar quotes, bind variables, return values, scenarios

## Compatibility

The component works with Talend Studio and with [Talaxie](https://talaxie.github.io/) ([talaxie.deilink.fr](https://talaxie.deilink.fr)), the open source alternative to Talend Studio.
Since version 2.0 the component is built for Java 17 and therefore needs a Studio and job runtime with Java 17 (Talend 8 or Talaxie).

Please download the component ONLY from the Releases section on the right side of this overview page.

## Build and tests

```bash
mvn clean install       # test, assemble the component into target/components
```

- `TestParseSQL`, `TestParserIssues`: the parser.
- `TestTemplates`: translates and compiles the javajet templates and generates them with the default settings ([mock-talend-javajet](https://github.com/jlolling/mock-talend-javajet)).
- `TestTemplatesGenerated`: generates the job code from the real templates, compiles and runs it.
