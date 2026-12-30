package core.parsing.replace;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import core.DBS;
import core.args.UndefinedArgAction;
import core.dataset.DataSet;
import core.dataset.Field;
import core.dataset.Record;
import core.parsing.Concretizer;
import core.parsing.string.TextBlock;
import core.parsing.string.StringBlock;
import core.performer.Context;
import core.performer.DBSConnection;
import core.performer.Performer;
import util.Colls;

public class SubBlockConcretizer extends Concretizer {

	private StringConcretizer main = null;
	private DBS program = null;
	private String rowSeparator = "\n";
	private String columnSeparator = ", ";

	public SubBlockConcretizer(Performer performer, StringConcretizer main, boolean forSQL) {
		super(performer, forSQL);
		this.main = main;
		if (performer != null) {
			rowSeparator = performer.getSubqueryRowSeparator();
			columnSeparator = performer.getSubqueryColumnSeparator();
		}
	}

	public SubBlockConcretizer(DBS program, boolean forSQL) {
		super(null, forSQL);
		this.program = program;
	}

	private void concretizeMultiOpTranslation(TextBlock sql) {
		if (!sql.contains("@$", true))
			return;

		if (sql.contains("@$MULTIOP{", true))
			MultiOpTranslator.translate(sql);
	}

	public static final String regexSubQuery = "(@query|@q)(=(?<conn>.*))?"
			+ "\\{(?<sql>[^\\}]*)\\}(\\[(?<qfield>.*)\\])?(::(native|\\.))?"
			+ "|(@previousquery|@prevquery|@prevq)(\\[(?<pqfield>.*)\\])?";

	private static final Pattern patternSubQuery = Pattern.compile(regexSubQuery,
			Pattern.DOTALL | Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);

	private void concretizeSubQuery(TextBlock sql, Context context) {
//		if (performer == null)
//			return;

		if (!sql.contains("@query") && 
			!sql.contains("@q") &&
			!sql.contains("@previousquery") &&
			!sql.contains("@prevquery") &&
			!sql.contains("@prevq"))
			return;

		String field = null;

		Matcher matcher = patternSubQuery.matcher(sql.toString());

		boolean hasPreviousQuery = false;

		// Record record = null;
		DataSet ds = null;

		while (matcher.find()) {

			String found = matcher.group(0);
			String lowerPattern = found.toLowerCase();

			if (lowerPattern.startsWith("@query=") || lowerPattern.startsWith("@query{") ||
				lowerPattern.startsWith("@q=") || lowerPattern.startsWith("@q{")) {

				String subSQL = matcher.group("sql");
				String connId = matcher.group("conn");

				if (connId == null) {
					if (performer != null)
						connId = performer.getConcreteConnectionId(context);
					else 
						connId = program.mainConnectionId;
					
					if (connId == null)
						throw new RuntimeException("Não foi identificada a conexão para a subquery");
				}

				ds = subquery(subSQL, connId);

//				previousQueryResult = queryResult;
				hasPreviousQuery = true;

				String f = matcher.group("qfield");
				if (f != null)
					field = f;

			} else if (found.startsWith("@previousquery")||
					found.startsWith("@prevquery")||
					found.startsWith("@prevq")) {

				if (!hasPreviousQuery)
					throw new RuntimeException("Não existe query referida para @previousquery");

				String f = matcher.group("pqfield");
				if (f != null)
					field = f;

				ds = performer.getPreviousSubqueryResult();
				ds.beforeFirst();
//				if (psr != null)
//					field = psr.getField(fieldId);
			}

			boolean isNative = lowerPattern.endsWith("::native") || lowerPattern.endsWith("::.");
			concretizeSubqueryResult(sql, found, ds, field, isNative, rowSeparator, columnSeparator);

		}

	}

	private DataSet subquery(String subSQL, String connId) {
		if (performer != null)
			return performer.subquery(connId, subSQL);
		else {
			DBSConnection conn = program.getConnection(connId);
			return conn.query(subSQL, null);
		}
	}

	private void concretizeSubqueryResult(TextBlock sql, String substring, DataSet result, String field, boolean isNative,
			String rowSeparator, String colSeparator) {
		// field = null >> todos os campos
		int cols = 1;
		if (field == null)
			cols = result.getFieldCount();

		boolean tupleRequiresParenthesis = (cols > 1) && (rowSeparator.trim().equals(colSeparator.trim()));

		int rows = 0;

		String r = "";

		while (result.next()) {
			rows++;

			if (tupleRequiresParenthesis) {
				if (rows == 2)
					r = "(" + r + ")";
			}

			Record record = result.currentRecord();
			String s = getSubqueryFieldValues(record, field, isNative, colSeparator);
			if (tupleRequiresParenthesis) {
				if (rows >= 2)
					s = "(" + s + ")";
			}

			if (!"".equals(r))
				r += rowSeparator;

			r += s;
		}

		sql.replace(substring, r);
	}

	private String getSubqueryFieldValues(Record record, String field, boolean isNative, String colSeparator) {
		if (field != null) {
			Field f = record.getField(field);
			String r = getFieldValue(record, f, isNative);
			return r;
		}

		String r = "";
		for (Field f : record.getFields()) {
			String s = getFieldValue(record, f, isNative);
			if (!"".equals(r))
				r += colSeparator;
			r += s;
		}
		return r;

	}

	public static final String regexCondBlock = "@(?<type>if\\([^)]*\\)|ifhas|ifhasany)\\{(?<ifblock>[^}]*)\\}(?:@else\\{(?<elseblock>[^}]*)\\})?";

	private static final Pattern patternCondBlock = Pattern.compile(regexCondBlock,
			Pattern.DOTALL | Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);

	private void concretizeConditionalBlocks(TextBlock sql, Context context) {

		sql.replace(patternCondBlock, (matcher) -> {
			String type = matcher.group("type");
			String ifblock = matcher.group("ifblock");
			if (ifblock == null)
				ifblock = "";
			String elseblock = matcher.group("elseblock");
			if (elseblock == null)
				elseblock = "";
			return activatedConditionalBlock(type, ifblock, elseblock, context);
		});

	}

	private List<String> listRefsByNullCondition(Map<String, String> valByRef, boolean ifNull, boolean ifNotNull) {
		return Colls.filter(valByRef.keySet(), (k) -> {
			String v = valByRef.get(k);

			boolean isNull = (v == null || "null".equals(v));
			if (isNull) {
				return ifNull;
			} else {
				return ifNotNull;
			}
		});
	}

	private String activatedConditionalBlock(String type, String ifblock, String elseblock, Context context) {
		TextBlock ifb = newStringBuilder(ifblock);
		if (main != null)
			main.concretizeReferences(ifb, context, UndefinedArgAction.NULL); 
				// precisa ser NULL, pra identificar argumentos indefinidos

		if (type.equalsIgnoreCase("ifhas") || type.equalsIgnoreCase("ifhasany")) {
			List<String> nulls = listRefsByNullCondition(ifb.history().getReplacements(), true, false);
			if (nulls.isEmpty())
				return ifblock; // tanto ifhas quanto ifhasany

			// passou daqui, tem refs nulas

			if (type.equalsIgnoreCase("ifhas"))
				return elseblock;
			// passou daqui, é ifhasany

			List<String> notNulls = listRefsByNullCondition(ifb.history().getReplacements(), false, true);
			if (notNulls.isEmpty())
				return elseblock;
			else
				return ifblock;
		}

		if (type.startsWith("if(")) {
			String cond = extractIfCondition(type);
			Boolean b = main.concretizeAsBoolean(cond, context);
			if (b != null && b)
				return ifblock;
			else
				return elseblock;
		}

		throw new RuntimeException("Tipo de bloco condicional não suportado: " + type);
	}

	private String extractIfCondition(String type) {
		if (type == null || !type.startsWith("if(")) {
			return "";
		}
		int start = type.indexOf('(');
		int end = type.lastIndexOf(')');
		if (start == -1 || end == -1 || start >= end) {
			return "";
		}
		return type.substring(start + 1, end);
	}

	public void concretizeBlocks(TextBlock sql, Context context) {
		concretizeMultiOpTranslation(sql);
		if (main != null)
			concretizeConditionalBlocks(sql, context);
		concretizeSubQuery(sql, context);
		concretizeLiteralBlocks(sql);
	}

	public String concretizeBlocks(String sql, Context context) {
		TextBlock b = new StringBlock(sql);
		concretizeBlocks(b, context);
		return b.toString();
	}

	public static final String regexLiteralBlock = "@literal\\{(?<content>[^}]*)\\}";

	private static final Pattern patternLiteralBlock = Pattern.compile(regexLiteralBlock,
			Pattern.DOTALL | Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);

	private Map<String, String> scrambleMap = new HashMap<>();

	public void scrambleLiteralBlocks(TextBlock sql) {
		sql.replace(patternLiteralBlock, (matcher) -> {
			String content = matcher.group("content");
			String key = generateScrambleKey();
			scrambleMap.put(key, content);
			return key;
		});

	}

	void concretizeLiteralBlocks(TextBlock sql) {
		sql.replace(patternLiteralBlock, (matcher) -> {
			String content = matcher.group("content");
			return content;
		});

	}

	private String generateScrambleKey() {
		String r = null;
		int i = 1;
		do {
			String rand = (Math.random() + "").replace("0.", "");
			r = "##_SCRAMBLE_" + rand + "_SCRAMBLE_##";
			i++;
		} while (scrambleMap.get(r) != null && i < 500);

		if (i >= 500)
			throw new RuntimeException("Erro interno. Repetição de chave SCRAMBLE");

		return r;
	}

	public void unscrambleLiteralBlocks(TextBlock sql) {
		for (String key : scrambleMap.keySet()) {
			String content = scrambleMap.get(key);
			sql.replace(key, content);
		}
	}

	public String getFieldValue(Record record, Field field, boolean isNative) {
		if (record != null) {
			return record.valueAsString(field, getLanguage(), forSQL);
		} else {
			if (forSQL)
				return "null";
			else
				return "";
		}

	}

	public String getRowSeparator() {
		return rowSeparator;
	}

	public void setRowSeparator(String rowSeparator) {
		this.rowSeparator = rowSeparator;
	}

	public String getColumnSeparator() {
		return columnSeparator;
	}

	public void setColumnSeparator(String columnSeparator) {
		this.columnSeparator = columnSeparator;
	}

	
}

