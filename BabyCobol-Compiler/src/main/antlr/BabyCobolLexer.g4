lexer grammar BabyCobolLexer;

// Boolean literals
fragment TRUE   : 'TRUE';
fragment FALSE  : 'FALSE';
BOOLEAN_LITERAL : TRUE | FALSE;

// Logical operators
AND             : 'AND';
OR              : 'OR';
NOT             : 'NOT';
ALSO            : 'ALSO';

// Relational keywords
EQUALS              : 'EQUAL';
NOT_EQUALS          : 'NOT' 'EQUAL';
GREATER_THAN        : 'GREATER' 'THAN';
LESS_THAN           : 'LESS' 'THAN';
GREATER_OR_EQUAL    : 'GREATER' 'THAN' 'OR' 'EQUAL';
LESS_OR_EQUAL       : 'LESS' 'THAN' 'OR' 'EQUAL';

// Parentheses
LPAREN          : '(';
RPAREN          : ')';

// ----- Symbolic Operators -----
EQ      : '=';
NEQ     : '!=';
GT      : '>';
LT      : '<';
GTE     : '>=';
LTE     : '<=';

// ----- Infix Operators -----
PLUS  : '+' ;
MINUS : '-' ;
STAR  : '*' ;
SLASH : '/' ;

// Keywords
PROCEDURE: 'PROCEDURE';
ACCEPT   : 'ACCEPT';
ALTER    : 'ALTER';
GO       : 'GO';
TO       : 'TO';
PROCEED  : 'PROCEED';
IF       : 'IF';
THEN     : 'THEN';
ELSE     : 'ELSE';
END      : 'END';
PERFORM  : 'PERFORM';
THROUGH  : 'THROUGH';
TIMES    : 'TIMES';
SIGNAL   : 'SIGNAL';
ON       : 'ON';
OFF      : 'OFF';
ERROR    : 'ERROR';
COPY     : 'COPY';
REPLACING: 'REPLACING';
DISPLAY  : 'DISPLAY';
WITH     : 'WITH';
NO       : 'NO';
ADVANCING: 'ADVANCING';
DELIMITED: 'DELIMITED';
SIZE     : 'SIZE';
SPACE    : 'SPACE';

IDENTIFICATION : 'IDENTIFICATION';
DIVISION : 'DIVISION';
PROGRAM_ID: 'PROGRAM-ID';
AUTHOR   : 'AUTHOR';
INSTALLATION: 'INSTALLATION';
DATE_WRITTEN: 'DATE-WRITTEN';
DATE_COMPILED: 'DATE-COMPILED';
SECURITY : 'SECURITY';

DATA     : 'DATA';
PICTURE  : 'PICTURE';
IS       : 'IS' -> pushMode(REP_MODE);
LIKE     : 'LIKE';
OCCURS   : 'OCCURS';
OF       : 'OF';

MOVE         : 'MOVE';
SPACES       : 'SPACES';
HIGH_VALUES  : 'HIGH-VALUES';
LOW_VALUES   : 'LOW-VALUES';

ADD      : 'ADD';
CALL     : 'CALL';
DIVIDE   : 'DIVIDE';
BY       : 'BY';
MULTIPLY : 'MULTIPLY';
SUBTRACT : 'SUBTRACT';
FROM     : 'FROM';
EVALUATE : 'EVALUATE';
WHEN     : 'WHEN';
OTHER    : 'OTHER';

LOOP     : 'LOOP';
VARYING  : 'VARYING';
WHILE    : 'WHILE';
UNTIL    : 'UNTIL';


GIVING : 'GIVING';
USING : 'USING';
REFERENCE: 'REFERENCE';
CONTENT: 'CONTENT';
VALUE: 'VALUE';
INTO: 'INTO';
REMAINDER: 'REMAINDER';
NEXT: 'NEXT';
SENTENCE: 'SENTENCE';
STOP: 'STOP';


// Special characters
PERIOD   : '.';  // End of statement



// Identifiers and literals
ID : [a-zA-Z] [a-zA-Z0-9_-]* ;
NUMBER   : [0-9]+;
STRING   : '"' (~["\r\n])* '"' | '\'' (~['\r\n])* '\'';
QUOTED_LITERAL : '===' .*? '===';

INDEX    : LPAREN NUMBER RPAREN;

// Whitespace handling
WS       : [ \t\r\n]+ -> skip;  // Skip whitespace


mode REP_MODE;
REPRESENTATION : ([SV9AXZ] (LPAR [0-9]+ RPAR)?)+ ;
LPAR : '(' ;
RPAR : ')' ;
REP_OCCURS : 'OCCURS' -> popMode, type(OCCURS);
REP_PERIOD : '.' -> popMode, type(PERIOD);
WHITESPACE : [ \t\r\n]+ -> skip;
