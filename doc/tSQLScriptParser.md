# tSQLScriptParser

Talend component that splits a SQL script into single statements and iterates over them. A database component in the iteration (`tDBRow`, `tPostgresqlRow`, `tMysqlRow` ...) runs one statement per iteration.

> **Applies to:** component version 2.0 (`pom.xml`), code state December 2026.

## Contents

1. [How it works](#how-it-works)
2. [Installation](#installation)
3. [Quick start](#quick-start)
4. [Basic settings](#basic-settings)
5. [How the script is split](#how-the-script-is-split)
6. [Bind variables and prepared statements](#bind-variables-and-prepared-statements)
7. [Return values](#return-values)
8. [Scenarios](#scenarios)
9. [Known limitations](#known-limitations)
10. [Troubleshooting](#troubleshooting)

## How it works

1. The component takes the script from the *SQL script* field or reads it from a file.
2. It splits the script into statements (see [How the script is split](#how-the-script-is-split)) before the iteration starts.
3. For every statement it starts one iteration of the *Iterate* flow and sets the return values `STATEMENT_SQL`, `STATEMENT_INDEX` and `STATEMENT_TYPE`.

The component has no database connection itself. It only prepares the statements; the component in the iteration runs them. Transactions are handled by the connection, commit and rollback components of the job (see [Scenarios](#scenarios)).

## Installation

- Since version 2.0 the component is built for **Java 17**. It needs a Talend Studio and a job runtime with Java 17 (Talend 8 or [Talaxie](https://talaxie.github.io/)).
- Download the component from the [Releases](https://github.com/jlolling/talendcomp_tSQLScriptParser/releases) of the project, or build it with `mvn install` (folder `target/components/tSQLScriptParser`).
- Copy the folder `tSQLScriptParser` into the user component folder of your Studio.
- The component is in the palette under **Databases**.

## Quick start

1. Place a `tSQLScriptParser` and a `tDBRow` (or a database specific row component) in the job.
2. **SQL script:** `"create table t (a int); insert into t values (1);"`.
3. Connect the parser with *Iterate* (right click > *Row* > *Iterate*) to the row component.
4. **Query** of the row component: `((String) globalMap.get("tSQLScriptParser_1_STATEMENT_SQL"))`.
5. Run the job: the row component runs both statements, one per iteration.

## Basic settings

The column *Input* names the kind of field:

| Input | Meaning |
|---|---|
| **Java code** (type) | Text field. The content is put into the generated job code as a Java expression of the given type: text in double quotes (`"UTF-8"`). Context variables, `globalMap` values and method calls are possible (`context.sql_file`). |
| **Check box** | On or off. Fixed when the job code is generated. |

| Setting (UI label) | Internal name | Input | Required | Default | Description |
|---|---|---|---|---|---|
| Read script from file | `READ_FROM_FILE` | Check box | | off | On: the script is read from a file. Off: the script is the content of *SQL script*. |
| File \*.sql | `SCRIPT_FILE` | Java code (String, file path) | yes | `"/path/to/myscript.sql"` | Only with *Read script from file*: the script file. Windows (CR LF) and old Mac (CR) line breaks are converted to LF. |
| File encoding | `FILE_ENCODING` | Java code (String) | | `"UTF-8"` | Only with *Read script from file*: the encoding of the file. Empty means the default encoding of the JVM. |
| SQL script | `SQL_SCRIPT` | Java code (String) | yes | `"update mytable set somefield=1; call my_procedure();"` | Only without *Read script from file*: the script. Line breaks in the field are part of the script, like the query of a database input component. Do not break lines outside of string literals. |
| Remove block comments (line comments are always removed) | `REMOVE_COMMENTS` | Check box | | off | Removes block comments (`/* ... */`). They are kept by default because Oracle hints are block comments (`/*+ parallel(4) */`). Line comments (`-- ...`) are **always** removed. |
| Detect block statements | `USE_SCRIPT_DETECTING` | Check box | | on | Detects PL/SQL blocks and procedure code, which contain `;` themselves (see [PL/SQL blocks](#plsql-blocks)). Off: every `;` ends a statement. |
| Detect bind variables like :var1 and replace it by prepared parameter ? | `DETECTING_BIND_VARIABLES` | Check box | | on | Replaces named bind variables (`:customer_id`) by `?` (see [Bind variables](#bind-variables-and-prepared-statements)). Off: the statements keep `:name`. |

There are no advanced settings besides the release label.

## How the script is split

- A `;` ends a statement. The `;` is not part of the statement, leading and trailing white space is removed.
- A `;` inside a text constant (`'a;b'`), inside double quotes (`"a;b"`, a quoted identifier or a MySQL string), inside a PostgreSQL dollar quote (`$$ ... $$`, `$body$ ... $body$`) or inside a comment does not end a statement. Two single quotes inside a text (`'it''s'`) are part of the text.
- Line comments (`-- ...`) are removed. Block comments are kept unless *Remove Comments* is on.
- Empty statements (`;;`, a script of only comments) are skipped.
- The last statement does not need a `;`.

### PL/SQL blocks

With *Detect block statements* a statement that starts with one of these keywords is a block:

`DECLARE`, `BEGIN`, `CREATE [OR REPLACE] PROCEDURE`, `CREATE [OR REPLACE] FUNCTION`, `CREATE [OR REPLACE] PACKAGE`, `CREATE [OR REPLACE] TRIGGER`

A block ends with a line that contains only `/` (the SQL\*Plus convention), or at the end of the script. The `;` inside the block are kept:

```sql
update t set a = 1;
begin
  my_proc();
end;
/
select 1 from dual;
```

gives three statements, the second is `begin\n  my_proc();\nend;`.

### PostgreSQL dollar quotes

Code in dollar quotes (`$$ ... $$` or `$tag$ ... $tag$`) is taken as is: its `;`, comments, `?` and `:name` are not changed. The statement ends with the next `;` after the closing quote, also for `CREATE FUNCTION` (no `/` line needed):

```sql
create or replace function add_one(x integer) returns integer as $body$
begin
  return x + 1;
end;
$body$ language plpgsql;
do $$ begin perform add_one(1); end $$;
select add_one(2);
```

gives three statements. A `$` after a letter, digit or `_` is part of a name (`v$session`), `$1` is a positional parameter.

## Bind variables and prepared statements

A statement with `?` or with named bind variables (`:name`) is a prepared statement. With *Detect bind variables* every `:name` (letters, digits, `_`, `$`, `#`) is replaced by `?`:

```sql
insert into t (a, b) values (:a, :b)
```

becomes `insert into t (a, b) values (?, ?)`. Text constants, quoted identifiers and comments are not changed, and PostgreSQL casts (`x::text`) are no bind variables.

The parameter values are set in the row component: activate *Use PreparedStatement* in its advanced settings and set the values by index (1, 2 ...), in the order of the `?` in the statement.

## Return values

| Name | Type | Available | Description |
|---|---|---|---|
| `STATEMENT_COUNT` | Integer | flow | Number of statements of the script. Set before the first iteration, also if the script is empty (`0`). |
| `STATEMENT_INDEX` | Integer | flow | Index of the current statement, starting with **0**. |
| `STATEMENT_SQL` | String | flow | The current statement. |
| `STATEMENT_TYPE` | String | flow | `query` (`select`, `with ... select`, `explain`, `show`, `values`, or starting with `(`), `update` (`insert`, `update`, `delete`, also `with ... insert/update/delete`), `start` (SQL\*Plus `start` / `@`) or `other` (everything else: DDL, `call`, `merge`, blocks). Leading comments are skipped. |
| `ERROR_MESSAGE` | String | after | The error message if the file could not be read. |

Read them in the iteration with `((String) globalMap.get("tSQLScriptParser_1_STATEMENT_SQL"))`.

## Scenarios

### Run all statements of a script

The simplest job: every statement runs in its own connection of the row component.

![Simple job with tMysqlRow](mysql_example.png)

### Transaction for the whole script

A separate connection component, the row component uses the existing connection, a commit after the subjob and a rollback on error. The script runs completely or not at all (as far as the database can roll back DDL).

![Job with connection, commit and rollback](scenario_row.png)

The example script shows a block comment, a line comment inside a statement and a `;` inside a text constant. It has two statements, `create table` and `update`; the `create index` line is a comment, including its `;`.

### Queries and other statements

`STATEMENT_TYPE` decides in *Run if* connections whether the statement is a query, whose result is read by an input component, or another statement for the row component.

![Queries and other statements](scenario_various_statements.png)

### Prepared statements

The statements contain `?`, the values are set in the row component (*Use PreparedStatement*).

![Script with prepared statements](tSQLScriptParser_example_with_prepared_statements.png)

### Generic job for script files

The file name comes from a context variable. Every statement runs in one transaction; on error the job rolls back and stops.

![Generic job running script files](tSQLScriptParser_Generic_script_job.png)

## Known limitations

- MySQL `DELIMITER` commands and SQL Server `GO` are not supported.
- Line comments cannot be kept.
- Up to version 1.7 `with ... select`, `explain`, `show` and `values` had the type `other`, and dollar quoted code was split at its `;`.

## Troubleshooting

| Message or effect | Cause and solution |
|---|---|
| `java.io.FileNotFoundException: <file>` | The script file does not exist or cannot be read. |
| `sql code cannot be null` | The script expression is `null`, for example an unset context variable. |
| A statement of a PL/SQL block is cut at the first `;` | *Detect block statements* is off, or the block does not start with one of the keywords above. |
| Two statements arrive as one | The `;` between them is inside an unclosed text constant, double quote or block comment. |
| `?` instead of `:name` in the statement | *Detect bind variables* is on. Switch it off if the database uses `:name` itself (for example in PL/SQL blocks this does not happen, they are never changed). |
