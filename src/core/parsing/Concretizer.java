package core.parsing;

import core.parsing.string.ScrambleBlock;
import core.parsing.string.TextBlock;
import core.performer.Performer;
import core.sql.DefaultLanguage;
import core.sql.Language;

public abstract class Concretizer {
	
	protected Performer performer;
	
	private Language language;

	public final boolean forSQL;
	
	public Concretizer(Performer performer, boolean forSQL) {
		super();
		this.performer = performer;
		this.forSQL = forSQL;
	}

	public void setLanguage(Language language) {
		this.language = language;
	}

	public Language getLanguage() {
		if (language == null)
			language = new DefaultLanguage();
		return language;
	}

	protected TextBlock newStringBuilder(String s) {
		return new ScrambleBlock(s);
	}

	protected TextBlock newStringBuilder() {
		return new ScrambleBlock();
	}

	
}
