package wenyanj.compiler.types;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 文言J 靜態型別系統的內部型別表示（與 Java 型別系統一一對應）。
 */
public sealed interface WType permits
        WType.PrimitiveType, WType.VoidType, WType.NullType,
        WType.ArrayType, WType.ClassType, WType.TypeVarType, WType.WildcardType {

    String toJavaSource();
    String displayName();

    default boolean isPrimitive() { return this instanceof PrimitiveType; }
    default boolean isNumeric() {
        return this instanceof PrimitiveType p && p != PrimitiveType.BOOLEAN;
    }
    default boolean isIntegral() {
        return this instanceof PrimitiveType p && (p == PrimitiveType.BYTE || p == PrimitiveType.SHORT
                || p == PrimitiveType.INT || p == PrimitiveType.LONG || p == PrimitiveType.CHAR);
    }
    default boolean isBoolean() { return this == PrimitiveType.BOOLEAN; }
    default boolean isVoid() { return this instanceof VoidType; }
    default boolean isReference() {
        return this instanceof ClassType || this instanceof ArrayType || this instanceof TypeVarType || this instanceof NullType;
    }
    default boolean isString() {
        return this instanceof ClassType c && "java.lang.String".equals(c.qualifiedName());
    }

    default WType boxed() {
        if (this instanceof PrimitiveType p) {
            return new ClassType(p.boxedQualifiedName(), List.of());
        }
        return this;
    }

    default PrimitiveType unboxed() {
        if (this instanceof PrimitiveType p) return p;
        if (this instanceof ClassType c) {
            return PrimitiveType.fromBoxedName(c.qualifiedName());
        }
        return null;
    }

    enum PrimitiveType implements WType {
        BYTE("byte", "字節", "java.lang.Byte", 1),
        SHORT("short", "短整", "java.lang.Short", 2),
        CHAR("char", "字", "java.lang.Character", 2),
        INT("int", "整", "java.lang.Integer", 3),
        LONG("long", "長整", "java.lang.Long", 4),
        FLOAT("float", "浮", "java.lang.Float", 5),
        DOUBLE("double", "實", "java.lang.Double", 6),
        BOOLEAN("boolean", "爻", "java.lang.Boolean", 0);

        private final String javaName;
        private final String kanjiName;
        private final String boxedName;
        private final int rank;

        PrimitiveType(String javaName, String kanjiName, String boxedName, int rank) {
            this.javaName = javaName;
            this.kanjiName = kanjiName;
            this.boxedName = boxedName;
            this.rank = rank;
        }

        public String boxedQualifiedName() { return boxedName; }
        public int numericRank() { return rank; }

        public boolean canWidenTo(PrimitiveType target) {
            if (this == target) return true;
            if (this == BOOLEAN || target == BOOLEAN) return false;
            return switch (this) {
                case BYTE -> target == SHORT || target == INT || target == LONG || target == FLOAT || target == DOUBLE;
                case SHORT -> target == INT || target == LONG || target == FLOAT || target == DOUBLE;
                case CHAR -> target == INT || target == LONG || target == FLOAT || target == DOUBLE;
                case INT -> target == LONG || target == FLOAT || target == DOUBLE;
                case LONG -> target == FLOAT || target == DOUBLE;
                case FLOAT -> target == DOUBLE;
                default -> false;
            };
        }

        public static PrimitiveType fromBoxedName(String qname) {
            for (PrimitiveType p : values()) {
                if (p.boxedName.equals(qname)) return p;
            }
            return null;
        }

        @Override public String toJavaSource() { return javaName; }
        @Override public String displayName() { return kanjiName + "(" + javaName + ")"; }
    }

    record VoidType() implements WType {
        public static final VoidType INSTANCE = new VoidType();
        @Override public String toJavaSource() { return "void"; }
        @Override public String displayName() { return "虛(void)"; }
    }

    record NullType() implements WType {
        public static final NullType INSTANCE = new NullType();
        @Override public String toJavaSource() { return "Object"; }
        @Override public String displayName() { return "無(null)"; }
    }

    record ArrayType(WType elementType) implements WType {
        @Override
        public String toJavaSource() {
            return elementType.toJavaSource() + "[]";
        }

        @Override
        public String displayName() {
            return "陣【" + elementType.displayName() + "】";
        }
    }

    record ClassType(String qualifiedName, List<WType> typeArgs) implements WType {
        public static final ClassType OBJECT = new ClassType("java.lang.Object", List.of());
        public static final ClassType STRING = new ClassType("java.lang.String", List.of());
        public static final ClassType THROWABLE = new ClassType("java.lang.Throwable", List.of());

        public ClassType(String qualifiedName) {
            this(qualifiedName, List.of());
        }

        public String simpleName() {
            int dot = qualifiedName.lastIndexOf('.');
            return dot >= 0 ? qualifiedName.substring(dot + 1) : qualifiedName;
        }

        @Override
        public String toJavaSource() {
            String base = formatJavaClassName(qualifiedName);
            if (typeArgs.isEmpty()) return base;
            String args = typeArgs.stream()
                    .map(a -> a.isPrimitive() ? a.boxed().toJavaSource() : a.toJavaSource())
                    .collect(Collectors.joining(", "));
            return base + "<" + args + ">";
        }

        @Override
        public String displayName() {
            String base = simpleName();
            if (typeArgs.isEmpty()) return base;
            String args = typeArgs.stream().map(WType::displayName).collect(Collectors.joining("、"));
            return base + "【" + args + "】";
        }

        private static String formatJavaClassName(String qname) {
            if (qname.startsWith("java.lang.")) {
                String rest = qname.substring("java.lang.".length());
                if (!rest.contains(".")) return rest;
            }
            if (qname.startsWith("wenyanj.std.")) {
                String rest = qname.substring("wenyanj.std.".length());
                if (!rest.contains(".")) return rest;
            }
            return qname;
        }
    }

    record TypeVarType(String name, List<WType> upperBounds) implements WType {
        @Override
        public String toJavaSource() {
            return name;
        }

        @Override
        public String displayName() {
            return name;
        }

        public WType erasure() {
            return upperBounds.isEmpty() ? ClassType.OBJECT : upperBounds.getFirst();
        }
    }

    enum WildcardKind { UNBOUNDED, EXTENDS, SUPER }

    record WildcardType(WildcardKind kind, WType bound) implements WType {
        @Override
        public String toJavaSource() {
            return switch (kind) {
                case UNBOUNDED -> "?";
                case EXTENDS -> "? extends " + (bound.isPrimitive() ? bound.boxed().toJavaSource() : bound.toJavaSource());
                case SUPER -> "? super " + (bound.isPrimitive() ? bound.boxed().toJavaSource() : bound.toJavaSource());
            };
        }

        @Override
        public String displayName() {
            return switch (kind) {
                case UNBOUNDED -> "？";
                case EXTENDS -> "？承 " + bound.displayName();
                case SUPER -> "？超 " + bound.displayName();
            };
        }
    }

    /**
     * 型別參數替換（用於泛型方法與欄位型別展開，如 列<String>.取(0) -> String）。
     */
    static WType substitute(WType type, Map<String, WType> mapping) {
        if (mapping.isEmpty()) return type;
        return switch (type) {
            case TypeVarType tv -> mapping.getOrDefault(tv.name(), tv);
            case ArrayType at -> new ArrayType(substitute(at.elementType(), mapping));
            case ClassType ct -> ct.typeArgs().isEmpty() ? ct : new ClassType(
                    ct.qualifiedName(),
                    ct.typeArgs().stream().map(a -> substitute(a, mapping)).toList()
            );
            case WildcardType wt -> wt.bound() == null ? wt : new WildcardType(wt.kind(), substitute(wt.bound(), mapping));
            default -> type;
        };
    }
}
