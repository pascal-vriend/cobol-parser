package errors;

import org.antlr.v4.runtime.*;

public class VerboseErrorListener extends BaseErrorListener {
    public static final VerboseErrorListener INSTANCE = new VerboseErrorListener();

    @Override
    public void syntaxError(Recognizer<?, ?> recognizer,
                            Object offendingSymbol,
                            int line, int charPositionInLine,
                            String msg, RecognitionException e) {
        System.err.printf("Syntax error at line %d:%d - %s%n", line, charPositionInLine, msg);
    }
}
