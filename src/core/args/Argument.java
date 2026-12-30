package core.args;

import java.util.ArrayList;

import core.DBS;
import core.parsing.replace.SubBlockConcretizer;
import util.Util;
import util.logical.Check;

public class Argument {

	public DBS program;

	private String name = null;

	public String label = null;

	private String value = null;

	private String rawValueList = null;
	private String[] valueList = null;

	private String defaultValue = null;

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
		String[] vl = getValueList();
		if (vl == null)
			return true;
		boolean r = Util.contains(vl, value);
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
		String[] vl = getValueList();
		if (vl != null)
			System.out.println("\"" + label() + "\" => Valores possíveis: " + Util.concat(vl, ", "));
		else
			System.out.println("\"" + label() + "\" => Não existe lista de valores");
	}

	public String[] getValueList() {
		if (valueList != null)
			return valueList;
		
		if (rawValueList != null) {
			if (rawValueList.startsWith("@query"))
				rawValueList = resolveExp(rawValueList);
			
			valueList = Util.splitByComma(rawValueList, true);
		}
		return valueList;
	}

	public void obtainArg(UndefinedArgAction undefinedAction) {
		if (useDefault) {
			if (defaultValue == null)
				throw new RuntimeException("Não foi definido valor default para o argumento " + name);
			applyDefaultValue();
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
		String dv = getDefaultValue();
		if (dv != null) {
			defaultExp = " (default " + dv + ")";
		}

		showDescriptions();

		if (getValueList() != null)
			describeValueList();

		value = DBS.inputQuery("Informe o valor para o argumento \"" + label() + "\"" + defaultExp + ": ");
		origin = Origin.USER;

		if (dv != null) {
			if ((value == null) || ("".equals(value))) {
				System.out.println("Assumido valor default " + dv);
				value = dv;
				origin = Origin.DEFAULT;
			}
		}
	}

	public String getValue(UndefinedArgAction undefinedAction) {
		if (value == null)
			obtainArg(undefinedAction);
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

	public void applyDefaultValue() {
		value = getDefaultValue();
		origin = Origin.DEFAULT;		
	}

	private String resolveExp(String exp) {
		SubBlockConcretizer s = new SubBlockConcretizer(program, false);
		s.setColumnSeparator("\t");
		s.setRowSeparator(", ");
		return s.concretizeBlocks(exp, null);
	}

//	private String resolveListExp(String exp) {
//		SubBlockConcretizer s = new SubBlockConcretizer(program, false);
//		return s.concretizeBlocks(exp, null);
//	}
	
	public boolean shouldIgnore() {
		return isUndefined() && undefinedAction == UndefinedArgAction.IGNORE;
	}

	public boolean isUndefined() {
		return value == null;
	}

	public void addDescription(String desc) {
		descriptions.add(desc);
	}

	public String getDefaultValue() {
		if (defaultValue != null && defaultValue.startsWith("@query"))
			defaultValue = resolveExp(defaultValue);
		return defaultValue;		
	}

	public void setValueList(String value) {
		rawValueList = value;
	}

	public String getRawValueList() {
		return rawValueList;
	}

	public void setDefaultValue(String value) {
		defaultValue = value;		
	}

	public String getRawDefaultValue() {
		return defaultValue;
	}
	
}
