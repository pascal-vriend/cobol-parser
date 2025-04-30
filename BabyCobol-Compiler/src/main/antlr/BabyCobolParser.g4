parser grammar BabyCobolParser;

options { tokenVocab=BabyCobolLexer; }

program
    : statement* EOF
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
    | identificationDivision
    | arithmeticStatement
    | dataDivision
    | evaluateStatement
    | loopStatement
    ;

acceptStatement
    : ACCEPT ID PERIOD
    ;

alterStatement
    : ALTER ID TO ID PERIOD
    ;

goToStatement
    : GO TO ID PERIOD
    ;

ifStatement
    : IF ID THEN statement+ END_IF PERIOD
    ;

performStatement
    : PERFORM ID PERIOD
    ;

signalStatement
    : SIGNAL ID PERIOD
    ;

copyStatement
    : COPY ID PERIOD
    ;

displayStatement
    : DISPLAY ID PERIOD
    ;

identificationDivision
    : IDENTIFICATION DIVISION PERIOD
    ;

arithmeticStatement
    : ADD ID TO ID PERIOD
    | CALL ID PERIOD
    | DIVIDE ID BY ID PERIOD
    | MOVE ID TO ID PERIOD
    | MULTIPLY ID BY ID PERIOD
    | SUBTRACT ID FROM ID PERIOD
    ;

dataDivision
    : DATA DIVISION PERIOD
    ;

evaluateStatement
    : EVALUATE expression (evaluateBranch)+ END_EVALUATE PERIOD
    ;

evaluateBranch
    : WHEN expression (statement)+ ID PERIOD
    ;

loopStatement
    : LOOP (statement)+ END_LOOP PERIOD
    ;


expression
    : ID
    | NUMBER
    | STRING
    ;