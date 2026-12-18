# Talend component tSQLScriptParser

Splits a SQL script into single statements and iterates over them. The script comes from the component field or from a file. A database component in the iteration (`tDBRow`, `tPostgresqlRow` ...) runs one statement per iteration and takes it from the return value `STATEMENT_SQL`. PL/SQL blocks, comments, text constants and named bind variables are handled.

![Simple job](doc/mysql_example.png)

## Settings

The column *Input* names the kind of field:

| Input | Meaning |
|---|---|
| **Java code** (type) | Text field. The content is put into the generated job code as a Java expression of the given type: text in double quotes (`"UTF-8"`). Context variables, `globalMap` values and method calls are possible (`context.sql_file`). |
| **Check box** | On or off. Fixed when the job code is generated. |

| Setting (UI label) | Internal name | Input | Required | Default | Description |
|---|---|---|---|---|---|
| Read script from file | `READ_FROM_FILE` | Check box | | off | On: the script is read from a file. Off: the script is the content of *SQL script*. |
| File \*.sql | `SCRIPT_FILE` | Java code (String, file path) | yes | `"/path/to/myscript.sql"` | Only with *Read script from file*: the script file. Windows and old Mac line breaks are converted to LF. |
| File encoding | `FILE_ENCODING` | Java code (String) | | `"UTF-8"` | Only with *Read script from file*: the encoding of the file. Empty means the default encoding of the JVM. |
| SQL script | `SQL_SCRIPT` | Java code (String) | yes | `"update mytable set somefield=1; call my_procedure();"` | Only without *Read script from file*: the script. Line breaks in the field are part of the script. |
| Remove block comments (line comments are always removed) | `REMOVE_COMMENTS` | Check box | | off | Removes block comments (`/* ... */`). They are kept by default because Oracle hints are block comments. Line comments (`-- ...`) are always removed. |
| Detect block statements | `USE_SCRIPT_DETECTING` | Check box | | on | Keeps PL/SQL blocks and procedure code (`DECLARE`, `BEGIN`, `CREATE PROCEDURE/FUNCTION/PACKAGE/TRIGGER`) together; such a block ends with a line containing only `/` or at the end of the script. Off: every `;` ends a statement. PostgreSQL dollar quotes (`$$ ... $$`) are always kept together. |
| Detect bind variables like :var1 and replace it by prepared parameter ? | `DETECTING_BIND_VARIABLES` | Check box | | on | Replaces named bind variables (`:customer_id`) by `?`, the values are set by index in the row component (*Use PreparedStatement*). Off: the statements keep `:name`. |

Return values for the iteration: `STATEMENT_SQL` (current statement), `STATEMENT_INDEX` (starting with 0), `STATEMENT_TYPE` (`query`, `update`, `start` or `other`) and `STATEMENT_COUNT`. Details in the documentation.

## Documentation

- [tSQLScriptParser](doc/tSQLScriptParser.md): settings, how the script is split, bind variables, scenarios

## Compatibility

The component works with Talend Studio and with [Talaxie](https://talaxie.github.io/), the open source alternative to Talend Studio.
Since version 2.0 the component is built for Java 17 and therefore needs a Studio and job runtime with Java 17 (Talend 8 or Talaxie).

Please download the component ONLY from the Releases section on the right side of this overview page.

## Build and tests

```bash
mvn clean install       # test, assemble the component into target/components
```

- `TestParseSQL`, `TestParserIssues`: the parser.
- `TestTemplates`: translates and compiles the javajet templates and generates them with the default settings ([mock-talend-javajet](https://github.com/jlolling/mock-talend-javajet)).
- `TestTemplatesGenerated`: generates the job code from the real templates, compiles and runs it.
