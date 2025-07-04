parser grammar BabyCobolParser;

options { tokenVocab=BabyCobolLexer; }

@parser::members {
    private boolean seenS = false;
    private boolean seenV = false;
}

program
    : identificationDivision dataDivision? procedureDivision? EOF
    ;

//---------- identification division--------------
identificationDivision
    : IDENTIFICATION DIVISION PERIOD (identificationClause)*
    ;

identificationClause
    : key=PROGRAM_ID PERIOD value=atomic PERIOD
    | key=AUTHOR PERIOD value=atomic PERIOD
    | key=INSTALLATION PERIOD value=atomic PERIOD
    | key=DATE_WRITTEN PERIOD value=atomic PERIOD
    | key=DATE_COMPILED PERIOD value=atomic PERIOD
    | key=SECURITY PERIOD value=atomic PERIOD
    | copyStatement
    ;
//------------------------------------------------

//---------------- DATA DIVISION------------------
dataDivision
    : DATA DIVISION PERIOD (dataDescriptionEntry PERIOD)+
    ;

dataDescriptionEntry
    : levelNumber ID fieldClause? recordClause?
    | copyStatement
    ;

fieldClause
    : PICTURE IS representation
    | LIKE qualifiedName
    ;

recordClause
    : OCCURS NUMBER TIMES
    ;

levelNumber
    : n=NUMBER {
        String text = $n.text;
        if (text.length() > 2) {
            throw new RuntimeException("Invalid level number: level numbers must be exactly two digits long: " + text);
        }
        int val = Integer.parseInt(text);
        if (!(val == 77 || val == 66 || val == 88 || (val >= 1 && val <= 49))) {
            throw new RuntimeException("Invalid level number: " + val);
        }
    }
    ;


representation
    : rep=REPRESENTATION {
        String value = $rep.text;

        boolean seenS = false;
        boolean seenV = false;

        // Validate contents of the representation token
        java.util.regex.Matcher matcher = java.util.regex.Pattern
            .compile("[SV9AXZ](\\([0-9]+\\))?")
            .matcher(value);

        while (matcher.find()) {
            String token = matcher.group();
            if (token.startsWith("S")) {
                if (seenS) throw new RuntimeException("Duplicate 'S' in representation");
                seenS = true;
            } else if (token.startsWith("V")) {
                if (seenV) throw new RuntimeException("Duplicate 'V' in representation");
                seenV = true;
            }
        }

        if (!matcher.hitEnd()) {
            throw new RuntimeException("Invalid representation format: " + value);
        }
    }
    ;



//------------------------------------------------

procedureDivision
    : PROCEDURE DIVISION usingClause? PERIOD procedureSentences? procedureParagraph?
    ;

procedureSentences
    : sentence+
    ;

procedureParagraph
    : paragraph+
    ;

usingClause
    : (USING argument+)
    ;

argument
    : BY REFERENCE qualifiedName     #ByReferenceArg
    | BY CONTENT atomic              #ByContentArg
    | BY VALUE atomic                #ByValueArg
    ;

paragraph
    : ID PERIOD sentence+
    ;

sentence
    : statement+ PERIOD
    ;


statement
    : acceptStatement
    | alterStatement
    | moveStatement
    | goToStatement
    | ifStatement
    | performStatement
    | callStatement
    | signalStatement
    | copyStatement
    | displayStatement
    | arithmeticStatement
    | evaluateStatement
    | loopStatement
    | nextSentenceStatement
    | stopStatement
    ;


acceptStatement
    : ACCEPT qualifiedName+
    ;

moveStatement
    : MOVE moveValue TO qualifiedName+
    ;

moveValue
    : SPACES
    | HIGH_VALUES
    | LOW_VALUES
    | atomic
    ;

alterStatement
    : ALTER ID TO PROCEED TO qualifiedName
    ;

goToStatement
    : GO TO qualifiedName
    ;

nextSentenceStatement
    : NEXT SENTENCE
    ;

stopStatement
    : STOP
    ;


//--------------- if/else parsing---------------
ifStatement
    : IF booleanExpr THEN thenStatements+=statement+ (ELSE elseStatements+=statement+)? END?
    ;


booleanExpr
    : booleanExpr AND booleanTerm        #AndExpr
    | booleanExpr OR booleanTerm         #OrExpr
    | booleanTerm                        #ToTerm
    ;

booleanTerm
    : NOT booleanFactor                  #NotExpr
    | booleanFactor                      #ToFactor
    ;

booleanFactor
    : relation                           #RelationalCondition
    | BOOLEAN_LITERAL                    #LiteralCondition
    | qualifiedName                      #ConditionName
    | LPAREN booleanExpr RPAREN          #ParenthesizedCondition
    ;

relation
    : atomic relOp atomic                        #FullRelationalExpr
    | relOp atomic                               #LeftOmittedExpr
    | atomic boolRelOp BOOLEAN_LITERAL           #BooleanRelExpr
    | atomic                                     #RightOmittedExpr
    ;

boolRelOp
    : EQUALS
    | NOT_EQUALS
    | EQ
    | NEQ
    ;

relOp
    : EQUALS
    | NOT_EQUALS
    | GREATER_THAN
    | LESS_THAN
    | GREATER_OR_EQUAL
    | LESS_OR_EQUAL
    | EQ
    | NEQ
    | GT
    | LT
    | GTE
    | LTE
    ;
//----------------------------------------------

performStatement
    : PERFORM ID (THROUGH ID)? (NUMBER TIMES)?
    ;

callStatement
    : CALL (ID OF)? STRING usingClause?
    ;

signalStatement
    : SIGNAL (ID | OFF) ON ERROR
    ;

copyStatement
    : COPY STRING (REPLACING (QUOTED_LITERAL BY QUOTED_LITERAL)+)?
    ;

displayStatement
    : DISPLAY (atomic delimitedClause?) + (WITH NO ADVANCING)?
    ;

delimitedClause
    : DELIMITED BY (SIZE | SPACE | STRING)
    ;



arithmeticStatement
    : ADD (qualifiedName|NUMBER)+ TO (qualifiedName|NUMBER) (GIVING qualifiedName)*
    | DIVIDE (qualifiedName|NUMBER) INTO (qualifiedName|NUMBER)+ (GIVING qualifiedName+ (REMAINDER qualifiedName)?)?
    | MULTIPLY (qualifiedName|NUMBER) BY (qualifiedName | NUMBER)+ (GIVING qualifiedName)?
    | SUBTRACT (qualifiedName|NUMBER)+ FROM (qualifiedName|NUMBER)+ (GIVING qualifiedName)*
    ;


// evaluate statement parsing:
evaluateStatement
    : EVALUATE
        evalCondition=anyExpression (ALSO alsoConditions+=anyExpression)*
        whenClauseWithStatements+
      END
    ;

whenClauseWithStatements
    : whenClause statement+
    ;

whenClause
    : WHEN (
        whenConditions+=whenExpression+ (ALSO alsoConditions+=whenExpression+)*
      | OTHER
      )
    ;


whenExpression
    : fromExpression=anyExpression (THROUGH throughExpression=anyExpression)?
    ;

anyExpression
    : atomic (op+=(STAR | SLASH | PLUS | MINUS) atomic)*
    ;

loopStatement
    : LOOP loopElement* END
    ;

loopElement
    : varying
    | whileClause
    | untilClause
    | statement
    ;

whileClause
    : WHILE cond=booleanExpr
    ;

untilClause
    : UNTIL cond=booleanExpr
    ;

varying
    : VARYING (varName=qualifiedName)? varyingClause*
    ;

varyingClause
    : fromClause=from
    | toClause=to
    | byClause=by
    ;

from
    : FROM value=atomic
    ;

to
    : TO value=atomic
    ;

by
    : BY value=atomic
    ;


atomic
    : qualifiedName
    | NUMBER
    | STRING
    ;

qualifiedName
    : base=qualifiedPart (OF nested+=qualifiedPart)*
    ;

qualifiedPart
    : id=ID index=INDEX?
    ;