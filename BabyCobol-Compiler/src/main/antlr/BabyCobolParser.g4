parser grammar BabyCobolParser;

options { tokenVocab=BabyCobolLexer; }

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
    : LEVELNUMBER ID fieldClause? recordClause?
    | copyStatement
    ;

fieldClause
    : PICTURE IS REPRESENTATION
    | LIKE ID
    ;

recordClause
    : OCCURS NUMBER TIMES
    ;

//------------------------------------------------


procedureDivision
    :PROCEDURE DIVISION PERIOD sentence*
    ;

sentence
    : (statement)+ PERIOD
    ;


statement
    : acceptStatement
    | alterStatement
    | goToStatement
    | ifStatement
    | performStatement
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
    : ACCEPT ID+
    ;

alterStatement
    : ALTER ID TO PROCEED TO ID
    ;

goToStatement
    : GO TO ID
    ;

nextSentenceStatement
    : NEXT SENTENCE
    ;

stopStatement
    : STOP
    ;


//--------------- if/else parsing---------------
ifStatement
    : IF booleanExpr THEN? statement+ (ELSE statement+)? END PERIOD?
    | IF booleanExpr THEN? statement PERIOD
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
    | ID                                 #ConditionName
    | LPAREN booleanExpr RPAREN          #ParenthesizedCondition
    ;

relation
    : atomic boolRelOp BOOLEAN_LITERAL
    | atomic relOp atomic
    |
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

signalStatement
    : SIGNAL (ID | OFF) (ON ERROR)?
    ;

copyStatement
    : COPY STRING (REPLACING (QUOTED_LITERAL BY QUOTED_LITERAL)+)?
    ;

displayStatement
    : DISPLAY (atomic ( DELIMITED BY (SIZE| SPACE | STRING))?)+ (WITH NO ADVANCING)?
    ;


arithmeticStatement
    : ADD (ID|NUMBER)+ TO (ID|NUMBER) (GIVING ID)*
    | CALL STRING (USING argumentList)?
    | DIVIDE (ID|NUMBER) INTO ((ID)+ | ((ID|NUMBER) GIVING (ID+ | (ID REMAINDER ID))))
    | MOVE atomic TO ID+
    | MULTIPLY (ID|NUMBER) BY (ID | NUMBER)+ (GIVING ID)?
    | SUBTRACT (ID|NUMBER)+ FROM (ID|NUMBER)+ (GIVING ID)*
    ;

argumentList
    : argument (argument)*
    ;

argument
    : (BY REFERENCE ID | BY CONTENT NUMBER | BY VALUE NUMBER)
    ;


evaluateStatement
    : EVALUATE atomic (evaluateBranch)+ END_EVALUATE
    ;

evaluateBranch
    : WHEN atomic (statement)+
    ;

loopStatement
    : LOOP (statement)+ END_LOOP
    ;

atomic
    : ID
    | NUMBER
    | STRING
    ;
