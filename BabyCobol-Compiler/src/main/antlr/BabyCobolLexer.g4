lexer grammar BabyCobolLexer;

// Keywords
ACCEPT   : 'ACCEPT';
ALTER    : 'ALTER';
GO       : 'GO';
TO       : 'TO';
IF       : 'IF';
END_IF   : 'END-IF';
THEN     : 'THEN';
PERFORM  : 'PERFORM';
SIGNAL   : 'SIGNAL';
COPY     : 'COPY';
DISPLAY  : 'DISPLAY';
IDENTIFICATION : 'IDENTIFICATION';
DIVISION : 'DIVISION';
DATA     : 'DATA';
ADD      : 'ADD';
CALL     : 'CALL';
DIVIDE   : 'DIVIDE';
BY       : 'BY';
MOVE     : 'MOVE';
MULTIPLY : 'MULTIPLY';
SUBTRACT : 'SUBTRACT';
FROM     : 'FROM';
EVALUATE : 'EVALUATE';
END_EVALUATE : 'END-EVALUATE';
WHEN     : 'WHEN';
LOOP     : 'LOOP';
END_LOOP : 'END-LOOP';


// Identifiers and literals
ID       : [A-Z] ([A-Z0-9-])*;     // Alphanumeric identifiers
NUMBER   : [0-9]+;                 // Numeric literals
STRING   : '"' (~["\r\n])* '"' | '\'' (~['\r\n])* '\'';

// Special characters
PERIOD   : '.';  // End of statement

// Whitespace handling
WS       : [ \t\r\n]+ -> skip;  // Skip whitespace
