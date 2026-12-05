package wenyanj.compiler.ast;

import wenyanj.compiler.SourcePos;

import java.util.List;

/**
 * 型別參照（基本型、泛型類別、陣列、萬用字元）。
 */
public sealed interface TypeRef permits TypeRef.NamedType, TypeRef.ArrayType, TypeRef.WildcardType {
    SourcePos pos();

    record NamedType(String name, List<TypeRef> typeArgs, SourcePos pos) implements TypeRef {
        public NamedType(String name, SourcePos pos) {
            this(name, List.of(), pos);
        }

        @Override
        public String toString() {
            if (typeArgs.isEmpty()) return name;
            StringBuilder sb = new StringBuilder(name).append("【");
            for (int i = 0; i < typeArgs.size(); i++) {
                if (i > 0) sb.append("、");
                sb.append(typeArgs.get(i));
            }
            return sb.append("】").toString();
        }
    }

    record ArrayType(TypeRef elementType, SourcePos pos) implements TypeRef {
        @Override
        public String toString() {
            return "陣【" + elementType + "】";
        }
    }

    enum WildcardKind {
        UNBOUNDED, EXTENDS, SUPER
    }

    record WildcardType(WildcardKind kind, TypeRef bound, SourcePos pos) implements TypeRef {
        @Override
        public String toString() {
            return switch (kind) {
                case UNBOUNDED -> "？";
                case EXTENDS -> "？承 " + bound;
                case SUPER -> "？超 " + bound;
            };
        }
    }
}
