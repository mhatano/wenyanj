package wenyanj.compiler.lexer;

/**
 * 文言J 詞法記號類型。
 */
public enum TokenType {
    // Literals & Identifiers
    IDENT,          // 「名」
    STRING,         // 「「文」」 or 『文』
    CHAR,           // ‘字’ or '字'
    INT_LIT,        // 三、二十五、42
    LONG_LIT,       // 一億長、42L
    DOUBLE_LIT,     // 三點一四、三又一分四釐、3.14
    FLOAT_LIT,      // 三點一四浮、3.14f
    BOOL_LIT,       // 陽、陰
    NULL_LIT,       // 無

    // Brackets & Delimiters
    LPAREN,         // （ or (
    RPAREN,         // ） or )
    LGEN,           // 【
    RGEN,           // 】
    COMMA,          // 、 or ,

    // Package & Import
    KW_PACKAGE,     // 卷曰
    KW_IMPORT,      // 引
    KW_IMPORT_OPEN, // 吾嘗觀
    KW_IMPORT_CLOSE,// 之書

    // Modifiers
    KW_PUBLIC,      // 公
    KW_PRIVATE,     // 私
    KW_PROTECTED,   // 護
    KW_STATIC,      // 靜
    KW_FINAL,       // 常
    KW_ABSTRACT,    // 抽
    KW_OVERRIDE,    // 覆

    // Type Declarations
    KW_CLASS,       // 類
    KW_INTERFACE,   // 契
    KW_ENUM,        // 列舉
    KW_TYPE_PARAMS, // 具型參
    KW_EXTENDS,     // 承
    KW_SUPER_BOUND, // 超 (wildcard ? super T)
    KW_IMPLEMENTS,  // 行 (also used in lambda body arrow)
    KW_WILDCARD,    // ？ or ?

    // Closers
    KW_END_PREFIX,  // 是謂
    KW_END_CLASS,   // 之類也
    KW_END_IFACE,   // 之契也
    KW_END_ENUM,    // 之列舉也
    KW_END_CTOR,    // 之造也
    KW_END_FUNC,    // 之術也

    // Constructors & Methods / Functions
    KW_FUNC_DECL,   // 吾有一術
    KW_FUNC,        // 術
    KW_CTOR,        // 造
    KW_WANT_RUN,    // 欲行是術
    KW_PARAMS,      // 必先得
    KW_RETURNS,     // 必返
    KW_VOID_RET,    // 無返
    KW_THROWS,      // 可拋
    KW_FUNC_BODY,   // 乃行是術曰
    KW_CTOR_BODY,   // 乃行是造曰
    KW_RETURN,      // 乃得
    KW_RETURN_VOID, // 乃歸空 / 乃歸
    KW_LAMBDA,      // 匿術

    // Variables & Assignment
    KW_VAR_HAVE,    // 吾有
    KW_HAVE,        // 有
    KW_SAY,         // 曰
    KW_NAMED,       // 名之曰
    KW_IS_EXPR,     // 乃
    KW_PAST,        // 昔之
    KW_ZHE,         // 者
    KW_NOW,         // 今
    KW_ASSIGN_END,  // 是矣
    KW_IT,          // 其

    // Output shorthand
    KW_PRINT_IT,    // 書之
    KW_PRINT,       // 書

    // Expressions & Operators
    KW_ADD,         // 加
    KW_SUB,         // 減
    KW_MUL,         // 乘
    KW_DIV,         // 除
    KW_MOD,         // 餘
    KW_MOD_SUFFIX,  // 所餘幾何
    KW_BY,          // 以
    KW_NEG,         // 負
    KW_NOT,         // 非
    KW_AND,         // 且
    KW_OR,          // 或
    KW_GT,          // 大於
    KW_LT,          // 小於
    KW_LE,          // 不大於
    KW_GE,          // 不小於
    KW_EQ,          // 等於
    KW_NEQ,         // 不等於
    KW_INSTANCEOF,  // 屬
    KW_CAST,        // 化
    KW_AS,          // 為
    KW_NEW,         // 新造
    KW_NEW_ARRAY,   // 新造陣
    KW_LENGTH_KW,   // 長 (in 新造陣【整】長十)
    KW_APPLY,       // 施
    KW_CALL,        // 呼
    KW_SUPER_CTOR,  // 呼父造
    KW_ARG,         // 於
    KW_DOT,         // 之
    KW_INDEX,       // 之位
    KW_ARRAY_LEN,   // 之長
    KW_THIS,        // 己
    KW_SUPER,       // 父

    // Control Flow
    KW_IF,          // 若
    KW_ELIF,        // 或若
    KW_ELSE,        // 若非
    KW_END_BLOCK,   // 云云
    KW_FOREACH,     // 凡
    KW_IN,          // 中之
    KW_REPEAT,      // 為是
    KW_TIMES,       // 遍
    KW_LOOP_FOREVER,// 恆為是
    KW_WHILE,       // 當
    KW_WHILE_END,   // 之時
    KW_FOR_FROM,    // 自
    KW_FOR_TO,      // 至
    KW_SWITCH,      // 察
    KW_SWITCH_END,  // 之象
    KW_CASE,        // 若為
    KW_DEFAULT,     // 若餘者
    KW_BREAK,       // 乃止
    KW_CONTINUE,    // 乃續

    // Exceptions
    KW_TRY,         // 試
    KW_CATCH,       // 捕
    KW_FINALLY,     // 終
    KW_THROW,       // 拋

    // Built-in Type Keywords (unquoted Kanji type names)
    TYPE_NAME,      // 整、數、長整、實、倍、小數、浮、字、爻、言、物、虛、列、寫像、集、陣、異常...

    EOF
}
