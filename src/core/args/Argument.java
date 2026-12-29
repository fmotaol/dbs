package core.args;

import java.util.ArrayList;

import core.DBS;
import core.parsing.replace.StringConcretizer;
import util.Util;
import util.logical.Check;

public class Argument {

	public DBS program;

	private String name = null;

	public String label = null;

	private String value = null;

	public String[] valueList = null;

	public String defaultValue = null;

	public boolean useDefault = false;

	public Origin origin = null;

	private ArrayList<String> descriptions = new ArrayList<String>();

	public static UndefinedArgAction undefinedAction = UndefinedArgAction.ASK;

	public Argument(DBS program) {
		this.program = program;
	}

	public static void setUndefinedAction(String action) {
		undefinedAction = UndefinedArgAction.parse(action);
	}

	public int index() {
		return program.arguments.indexOf(this);
	}

	public boolean allowedValue(String value, boolean informError) {
		if (valueList == null)
			return true;
		boolean r = Util.contains(valueList, value);
		if (!r && informError) {
			System.out.println("Valor " + value + " não permitido em " + name);
			System.out.println();
			//describeValueList();
		}
		return r;
	}

	public void showDescriptions() {
		for (String d : descriptions)
			System.out.println("\"" + label() + "\" => " + d);
	}

	public void describeValueList() {
		if (valueList != null)
			System.out.println("\"" + label() + "\" => Valores possíveis: " + Util.concat(valueList, ", "));
		else
			System.out.println("\"" + label() + "\" => Não existe lista de valores");
	}

	public void obtainArg(UndefinedArgAction undefinedAction, StringConcretizer concretizer) {
		if (useDefault) {
			if (defaultValue == null)
				throw new RuntimeException("Não foi definido valor default para o argumento " + name);
			applyDefaultValue(concretizer);
			return;
		}

		switch (undefinedAction) {
		case ERROR:
			throw new RuntimeException("Não foi definido valor para o argumento " + name);

		case IGNORE:
			return;

		case NULL: {
			this.value = null;
			return;
		}

		case ASK: {
			requestUser();
		}
		}
	}

	public void requestUser() {
		do {
			internalRequestArg();
		} while (!allowedValue(value, true));
	}

	public String label() {
		String r = label;
		if (r == null)
			r = name;
		if (r == null)
			r = index() + "";
		return r;
	}

	private void internalRequestArg() {

		String defaultExp = "";
		if (defaultValue != null) {
			defaultExp = " (default " + defaultValue + ")";
		}

		showDescriptions();

		if (valueList != null)
			describeValueList();

		value = DBS.inputQuery("Informe o valor para o argumento \"" + label() + "\"" + defaultExp + ": ");
		origin = Origin.USER;

		if (defaultValue != null) {
			if ((value == null) || ("".equals(value))) {
				System.out.println("Assumido valor default " + defaultValue);
				value = defaultValue;
				origin = Origin.DEFAULT;
			}
		}
	}

	public String getValue(UndefinedArgAction undefinedAction, StringConcretizer concretizer) {
		if (value == null)
			obtainArg(undefinedAction, concretizer);
		return value;
	}

	public String getValue() {
		return getValue(undefinedAction);
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
//		if (Util.isNumber(name))
//			throw new RuntimeException("Nome de argumento não pode ser puramente numérico");
		this.name = name;
	}

	public void setValue(String value, Origin origin) {
		if (!allowedValue(value, true))
			throw new RuntimeException("Argumento inválido");
		this.value = value;
	}

	public static enum Origin {
		PROGRAM_INPUT, USER, FORCED, ARG_FILE, SAV_FILE, DEFAULT
	}

	@Override
	public String toString() {
		return getFullId() + " = " + Check.coalesce(value, "null");
	}

	public String getId() {
		if (name != null)
			return name;
		return index() + "";
	};

	public String getFullId() {
		String id = getId();
		return "arg[" + id + "]";
	};

	public Origin getOrigin() {
		if (origin == null) {
			getValue(); // força a obter o valor
		}
		return origin;
	}

	public void applyDefaultValue(StringConcretizer concretizer) {
		value = processValueIfNeeded(defaultValue, concretizer);
		origin = Origin.DEFAULT;
	}

	private String processValueIfNeeded(String exp, StringConcretizer concretizer) {
		if (exp.startsWith("@query"))
			return resolveExp(exp, concretizer);

		return exp;
	}

	private String resolveExp(String exp, StringConcretizer concretizer) {
		return concretizer.concretizeAll(exp);
	}

	public boolean shouldIgnore() {
		return isUndefined() && undefinedAction == UndefinedArgAction.IGNORE;
	}

	public boolean isUndefined() {
		return value == null;
	}

	public void addDescription(String desc) {
		descriptions.add(desc);
	}

}
