package de.jlo.talendcomp.dbtools.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Edge cases of the script parser: bind variables, prepared statement flags, PL/SQL blocks at the end of the script.
 */
public class TestParserIssues {

	private static SQLParser parse(String script) {
		SQLParser p = new SQLParser();
		p.parseScript(script);
		return p;
	}

	@Test
	public void testBindVariableBeforeParenthesis() {
		SQLParser p = parse("insert into t (a, b) values (:a, :b)");
		assertEquals(1, p.getStatementCount());
		assertEquals("insert into t (a, b) values (?, ?)", p.getStatementSQLAt(0));
		assertEquals(2, p.getStatementAt(0).getParams().size());
		assertEquals("b", p.getStatementAt(0).getParams().get(1).getName());
	}

	@Test
	public void testBindVariableNamePrefixOfOther() {
		SQLParser p = parse("select * from t where id = :id and id2 = :id2");
		assertEquals("select * from t where id = ? and id2 = ?", p.getStatementSQLAt(0));
	}

	@Test
	public void testBindVariableAtStatementEnd() {
		SQLParser p = parse("delete from t where id = :id;\nselect 1 from dual;");
		assertEquals(2, p.getStatementCount());
		assertEquals("delete from t where id = ?", p.getStatementSQLAt(0));
	}

	@Test
	public void testBindVariableLikeTextInStringIsKept() {
		SQLParser p = parse("update t set s = 'at 10:30 or :x' where id = :id");
		assertEquals("update t set s = 'at 10:30 or :x' where id = ?", p.getStatementSQLAt(0));
		assertEquals(1, p.getStatementAt(0).getParams().size());
	}

	@Test
	public void testPreparedFlagIsPerStatement() {
		SQLParser p = parse("delete from t where id = :id;\nselect 1 from dual;\nupdate t set a = 1");
		assertEquals(3, p.getStatementCount());
		assertTrue(p.getStatementAt(0).isPrepared());
		assertFalse("second statement has no parameter", p.getStatementAt(1).isPrepared());
		assertFalse("third statement has no parameter", p.getStatementAt(2).isPrepared());
	}

	@Test
	public void testLastStatementWithNamedParameter() {
		SQLParser p = parse("select 1 from dual;\nselect * from t where id = :id");
		assertEquals(2, p.getStatementCount());
		assertEquals("select * from t where id = ?", p.getStatementSQLAt(1));
		assertTrue(p.getStatementAt(1).hasNamedParams());
	}

	@Test
	public void testPostgresCastIsNoBindVariable() {
		SQLParser p = parse("select '1'::integer, x::text from t");
		assertEquals("select '1'::integer, x::text from t", p.getStatementSQLAt(0));
		assertFalse(p.getStatementAt(0).isPrepared());
	}

	@Test
	public void testPlsqlBlockAtEndWithoutSlash() {
		SQLParser p = parse("update t set a = 1;\nbegin\n  my_proc();\nend;\n");
		assertEquals(2, p.getStatementCount());
		assertEquals("begin\n  my_proc();\nend;", p.getStatementSQLAt(1));
	}

	@Test
	public void testPlsqlBlockWithSlash() {
		SQLParser p = parse("begin\n  my_proc();\nend;\n/\nupdate t set a = 1;");
		assertEquals(2, p.getStatementCount());
		assertEquals("update t set a = 1", p.getStatementSQLAt(1));
	}

	@Test
	public void testSemicolonInDoubleQuotedIdentifier() {
		SQLParser p = parse("select \"a;b\" from t; select 2 from t");
		assertEquals(2, p.getStatementCount());
		assertEquals("select \"a;b\" from t", p.getStatementSQLAt(0));
	}

	@Test
	public void testStatementTypes() {
		SQLParser p = parse("select 1 from t; insert into t values (1); create table x (a int)");
		assertEquals("query", p.getStatementTypeAt(0));
		assertEquals("update", p.getStatementTypeAt(1));
		assertEquals("other", p.getStatementTypeAt(2));
	}

	/**
	 * MySQL strings in double quotes may contain a single quote.
	 */
	@Test
	public void testDoubleQuotedStringWithSingleQuote() {
		SQLParser p = parse("insert into t values (\"it's\"); select 2 from t");
		assertEquals(2, p.getStatementCount());
		assertEquals("insert into t values (\"it's\")", p.getStatementSQLAt(0));
	}

	@Test
	public void testParameterNameInComment() {
		SQLParser p = parse("select * from t where a = ?/*first*/ and b = :second");
		assertEquals("select * from t where a = ?/*first*/ and b = ?", p.getStatementSQLAt(0));
		assertEquals("first", p.getStatementAt(0).getParams().get(0).getName());
		assertEquals("second", p.getStatementAt(0).getParams().get(1).getName());
	}

	@Test
	public void testStatementTypesOfQueries() {
		SQLParser p = parse("with c as (select 1 as a from t), d as (select a from c) select * from d;\n"
				+ "with recursive r(n) as (values (1) union all select n + 1 from r where n < 3) select n from r;\n"
				+ "with old as (select id from t where x = 'update') delete from t where id in (select id from old);\n"
				+ "/* hint */ select 1 from t;\n"
				+ "(select 1 from t) union (select 2 from t);\n"
				+ "explain select * from t;\n"
				+ "show tables;\n"
				+ "values (1), (2);\n"
				+ "merge into t using s on (t.id = s.id) when matched then update set a = 1;\n"
				+ "call my_proc()");
		assertEquals(10, p.getStatementCount());
		assertEquals("query", p.getStatementTypeAt(0));
		assertEquals("query", p.getStatementTypeAt(1));
		assertEquals("update", p.getStatementTypeAt(2));
		assertEquals("query", p.getStatementTypeAt(3));
		assertEquals("query", p.getStatementTypeAt(4));
		assertEquals("query", p.getStatementTypeAt(5));
		assertEquals("query", p.getStatementTypeAt(6));
		assertEquals("query", p.getStatementTypeAt(7));
		assertEquals("other", p.getStatementTypeAt(8));
		assertEquals("other", p.getStatementTypeAt(9));
	}

	@Test
	public void testPostgresDoBlock() {
		SQLParser p = parse("do $$\nbegin\n  perform 1;\n  raise notice 'a;b';\nend\n$$;\nselect 1;");
		assertEquals(2, p.getStatementCount());
		assertEquals("do $$\nbegin\n  perform 1;\n  raise notice 'a;b';\nend\n$$", p.getStatementSQLAt(0));
		assertEquals("select 1", p.getStatementSQLAt(1));
	}

	/**
	 * CREATE FUNCTION starts a block, the dollar quoted body ends it at the next ; without a / line.
	 */
	@Test
	public void testPostgresFunctionWithTag() {
		String function = "create or replace function f(x integer) returns integer as $body$\n"
				+ "declare\n  y integer := x; -- comment $$ inside\nbegin\n  return y + :z;\nend;\n$body$ language plpgsql";
		SQLParser p = parse(function + ";\nselect f(1);\n");
		assertEquals(2, p.getStatementCount());
		assertEquals(function, p.getStatementSQLAt(0));
		assertEquals("select f(1)", p.getStatementSQLAt(1));
	}

	@Test
	public void testDollarInNamesAndParameters() {
		SQLParser p = parse("select * from v$session where id = $1; select 'x$$y' from t");
		assertEquals(2, p.getStatementCount());
		assertEquals("select * from v$session where id = $1", p.getStatementSQLAt(0));
		assertEquals("select 'x$$y' from t", p.getStatementSQLAt(1));
	}

	@Test
	public void testBindVariableAfterDollarQuote() {
		SQLParser p = parse("insert into t (body, id) values ($$ :no_param ? $$, :id)");
		assertEquals("insert into t (body, id) values ($$ :no_param ? $$, ?)", p.getStatementSQLAt(0));
		assertEquals(1, p.getStatementAt(0).getParams().size());
		assertEquals("id", p.getStatementAt(0).getParams().get(0).getName());
	}

	@Test
	public void testRemoveComments() {
		SQLParser p = new SQLParser();
		p.setIncludeComments(false);
		p.parseScript("-- line comment\nselect /* block */ 1 from t; -- end\nselect 2 from t");
		assertEquals(2, p.getStatementCount());
		assertEquals("select  1 from t", p.getStatementSQLAt(0));
	}

}
