package de.jlo.talendcomp.dbtools.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import de.jlo.talendcomp.javajet.JavaSourceCompiler;
import de.jlo.talendcomp.javajet.JetComponent;
import de.jlo.talendcomp.javajet.mock.FakeNode;
import de.jlo.talendcomp.javajet.mock.FakeProcess;

/**
 * Generates the job code from the real templates of tSQLScriptParser (mock-talend-javajet),
 * compiles and runs it. The iteration body collects the return values of every statement,
 * like a tDBRow connected with the iterate flow would read them.
 */
public class TestTemplatesGenerated {

	/**
	 * Implemented by the compiled job class.
	 */
	public interface ParserJob {

		Map<String, Object> getGlobalMap();

		/**
		 * Runs begin, the iteration and end.
		 * @return per iteration: STATEMENT_INDEX, STATEMENT_SQL, STATEMENT_TYPE, STATEMENT_COUNT
		 */
		List<Object[]> run() throws Exception;

	}

	private static JetComponent component;

	@BeforeClass
	public static void loadComponent() {
		component = JetComponent.load(Paths.get("src/main/components/tSQLScriptParser"));
	}

	/**
	 * @param params parameters of the component: name, value, name, value ...
	 */
	private static ParserJob createJob(Object... params) throws Exception {
		FakeProcess process = new FakeProcess("script_job");
		FakeNode node = process.addNode(component.createNode("tSQLScriptParser_1"));
		for (int i = 0; i < params.length; i += 2) {
			node.setParam((String) params[i], params[i + 1]);
		}
		String className = "ParserJob" + System.nanoTime();
		String cid = "tSQLScriptParser_1";
		StringBuilder src = new StringBuilder();
		src.append("package jobgen;\n");
		src.append("public class ").append(className).append(" implements ").append(ParserJob.class.getCanonicalName()).append(" {\n");
		src.append("public final java.util.Map<String, Object> globalMap = new java.util.HashMap<>();\n");
		src.append("public java.util.Map<String, Object> getGlobalMap() { return globalMap; }\n");
		src.append("public java.util.List<Object[]> run() throws Exception {\n");
		src.append("java.util.List<Object[]> result = new java.util.ArrayList<>();\n");
		src.append(component.generate(JetComponent.BEGIN, node));
		// the iterated subjob
		src.append("result.add(new Object[] {globalMap.get(\"" + cid + "_STATEMENT_INDEX\"), globalMap.get(\"" + cid
				+ "_STATEMENT_SQL\"), globalMap.get(\"" + cid + "_STATEMENT_TYPE\"), globalMap.get(\"" + cid + "_STATEMENT_COUNT\")});\n");
		src.append(component.generate(JetComponent.END, node));
		src.append("return result;\n");
		src.append("}\n");
		src.append("}\n");
		Class<?> jobClass;
		try {
			jobClass = new JavaSourceCompiler().compile("jobgen." + className, src.toString());
		} catch (RuntimeException e) {
			throw new IllegalStateException(e.getMessage() + "\n----- generated job:\n" + src, e);
		}
		return (ParserJob) jobClass.getDeclaredConstructor().newInstance();
	}

	@Test
	public void testDefaultScript() throws Exception {
		List<Object[]> out = createJob().run();
		assertEquals(2, out.size());
		assertEquals(0, out.get(0)[0]);
		assertEquals("update mytable set somefield=1", out.get(0)[1]);
		assertEquals("update", out.get(0)[2]);
		assertEquals(2, out.get(0)[3]);
		assertEquals(1, out.get(1)[0]);
		assertEquals("call my_procedure()", out.get(1)[1]);
		assertEquals("other", out.get(1)[2]);
	}

	/**
	 * A script entered over several lines in the memo field.
	 */
	@Test
	public void testMultiLineScriptInField() throws Exception {
		List<Object[]> out = createJob("SQL_SCRIPT", "\"-- create\ncreate table t (a int);\nselect a\nfrom t;\"").run();
		assertEquals(2, out.size());
		// line comments are always removed
		assertEquals("create table t (a int)", out.get(0)[1]);
		assertEquals("select a\nfrom t", out.get(1)[1]);
		assertEquals("query", out.get(1)[2]);
	}

	/**
	 * Block comments are kept by default (Oracle hints), Remove Comments removes them.
	 */
	@Test
	public void testRemoveComments() throws Exception {
		String script = "\"select /*+ parallel(4) */ a from t;\"";
		assertEquals("select /*+ parallel(4) */ a from t", createJob("SQL_SCRIPT", script).run().get(0)[1]);
		assertEquals("select  a from t", createJob("SQL_SCRIPT", script, "REMOVE_COMMENTS", true).run().get(0)[1]);
	}

	@Test
	public void testReadFromFile() throws Exception {
		File f = File.createTempFile("script", ".sql");
		f.deleteOnExit();
		Files.write(f.toPath(), "update t set s = 'Grüße';\r\nbegin\r\n  p();\r\nend;\r\n/\r\nselect 1 from dual;\r\n".getBytes(StandardCharsets.ISO_8859_1));
		String path = f.getAbsolutePath().replace("\\", "/");
		List<Object[]> out = createJob("READ_FROM_FILE", true, "SCRIPT_FILE", "\"" + path + "\"", "FILE_ENCODING", "\"ISO-8859-1\"").run();
		assertEquals(3, out.size());
		assertEquals("update t set s = 'Grüße'", out.get(0)[1]);
		assertEquals("begin\n  p();\nend;", out.get(1)[1]);
		assertEquals("select 1 from dual", out.get(2)[1]);
	}

	@Test
	public void testBlockDetectionOff() throws Exception {
		List<Object[]> out = createJob("SQL_SCRIPT", "\"begin p1(); p2(); end;\"", "USE_SCRIPT_DETECTING", false).run();
		assertEquals(3, out.size());
	}

	@Test
	public void testBindVariables() throws Exception {
		List<Object[]> on = createJob("SQL_SCRIPT", "\"insert into t (a, b) values (:a, :b)\"").run();
		assertEquals("insert into t (a, b) values (?, ?)", on.get(0)[1]);
		List<Object[]> off = createJob("SQL_SCRIPT", "\"insert into t (a, b) values (:a, :b)\"", "DETECTING_BIND_VARIABLES", false).run();
		assertEquals("insert into t (a, b) values (:a, :b)", off.get(0)[1]);
	}

	@Test
	public void testEmptyScript() throws Exception {
		ParserJob job = createJob("SQL_SCRIPT", "\"  \"");
		List<Object[]> out = job.run();
		assertEquals(0, out.size());
		assertEquals(0, job.getGlobalMap().get("tSQLScriptParser_1_STATEMENT_COUNT"));
	}

	@Test
	public void testMissingFile() throws Exception {
		ParserJob job = createJob("READ_FROM_FILE", true, "SCRIPT_FILE", "\"/does/not/exist.sql\"");
		try {
			job.run();
			fail("missing file must fail");
		} catch (Exception e) {
			assertTrue(String.valueOf(job.getGlobalMap().get("tSQLScriptParser_1_ERROR_MESSAGE")).contains("exist.sql"));
		}
	}

}
