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
    : PROGRAM_ID PERIOD clauseValue PERIOD
    | AUTHOR PERIOD clauseValue PERIOD
    | INSTALLATION PERIOD clauseValue PERIOD
    | DATE_WRITTEN PERIOD clauseValue PERIOD
    | DATE_COMPILED PERIOD clauseValue PERIOD
    | SECURITY PERIOD clauseValue PERIOD
    | COPY ID PERIOD
    ;
clauseValue
    : ID
    | STRING
    | NUMBER
    ;
//------------------------------------------------

dataDivision
    : DATA DIVISION PERIOD
    ;

procedureDivision
    :PROCEDURE DIVISION PERIOD (statement PERIOD)*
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
    ;

acceptStatement
    : ACCEPT ID
    ;

alterStatement
    : ALTER ID TO PROCEED TO ID
    ;

goToStatement
    : GO TO ID
    ;

//--------------- if/else parsing---------------
ifStatement
    : IF condition statement+ (ELSE statement+)? END
    | IF condition statement PERIOD
    ;


condition
    : booleanExpr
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
    | LPAREN condition RPAREN            #ParenthesizedCondition
    ;

relation
    : atomic relOp atomic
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
    : PERFORM ID
    ;

signalStatement
    : SIGNAL ID
    ;

copyStatement
    : COPY STRING
    ;

displayStatement
    : DISPLAY (atomic ( DELIMITED BY (SIZE| SPACE | STRING))?)+ (WITH NO ADVANCING)?
    ;


arithmeticStatement
    : ADD (ID|NUMBER)+ TO ((ID (GIVING ID)*) | (NUMBER (GIVING ID)+)) PERIOD
    | CALL ID (USING argumentList)? PERIOD
    | DIVIDE (ID|NUMBER) INTO ((ID)+ | ((ID|NUMBER) GIVING (ID+ | (ID REMAINDER ID)))) PERIOD
    | MOVE atomic TO ID+ PERIOD
    | MULTIPLY (ID|NUMBER) BY (ID+ | (NUMBER+ GIVING ID)) PERIOD
    | SUBTRACT (ID|NUMBER)+ FROM ((ID (GIVING ID)*) | (NUMBER (GIVING ID)+)) PERIOD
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