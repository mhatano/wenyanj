package wenyanj.compiler.types;

import wenyanj.compiler.ast.Decl;
import wenyanj.compiler.ast.Modifier;
import wenyanj.compiler.ast.TypeRef;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 型別註冊表：管理文言J 內建漢字型別、標準函式庫（wenyanj.std.*）、JDK 類別反射資訊，以及使用者宣告之類/契/列舉。
 */
public final class TypeRegistry {
    public enum TypeKind { CLASS, ABSTRACT_CLASS, INTERFACE, ENUM }

    public record FieldSymbol(String name, WType type, Set<Modifier> modifiers, boolean initialized) {}

    public record MethodSymbol(
            String name,
            String javaName,
            List<String> typeParamNames,
            List<WType> paramTypes,
            WType returnType,
            boolean isStatic,
            boolean isAbstract,
            boolean isVarArgs
    ) {}

    public record CtorSymbol(List<WType> paramTypes, boolean isVarArgs) {}

    public static final class TypeSymbol {
        public final String qualifiedName;
        public final TypeKind kind;
        public final List<String> typeParamNames;
        public WType superClass;
        public final List<WType> interfaces = new ArrayList<>();
        public final Map<String, FieldSymbol> fields = new LinkedHashMap<>();
        public final List<CtorSymbol> constructors = new ArrayList<>();
        public final Map<String, List<MethodSymbol>> methods = new LinkedHashMap<>();

        public TypeSymbol(String qualifiedName, TypeKind kind, List<String> typeParamNames) {
            this.qualifiedName = qualifiedName;
            this.kind = kind;
            this.typeParamNames = List.copyOf(typeParamNames);
        }

        public void addMethod(MethodSymbol m) {
            methods.computeIfAbsent(m.name(), k -> new ArrayList<>()).add(m);
        }
    }

    // Kanji primitive aliases
    private static final Map<String, WType> PRIMITIVE_ALIASES = Map.ofEntries(
            Map.entry("整", WType.PrimitiveType.INT),
            Map.entry("數", WType.PrimitiveType.INT),
            Map.entry("長整", WType.PrimitiveType.LONG),
            Map.entry("長數", WType.PrimitiveType.LONG),
            Map.entry("短整", WType.PrimitiveType.SHORT),
            Map.entry("短數", WType.PrimitiveType.SHORT),
            Map.entry("字節", WType.PrimitiveType.BYTE),
            Map.entry("位元", WType.PrimitiveType.BYTE),
            Map.entry("浮", WType.PrimitiveType.FLOAT),
            Map.entry("單浮", WType.PrimitiveType.FLOAT),
            Map.entry("實", WType.PrimitiveType.DOUBLE),
            Map.entry("倍", WType.PrimitiveType.DOUBLE),
            Map.entry("小數", WType.PrimitiveType.DOUBLE),
            Map.entry("字", WType.PrimitiveType.CHAR),
            Map.entry("爻", WType.PrimitiveType.BOOLEAN),
            Map.entry("虛", WType.VoidType.INSTANCE),
            Map.entry("空", WType.VoidType.INSTANCE)
    );

    // Kanji direct aliases to JDK classes
    private static final Map<String, String> JDK_ALIASES = Map.ofEntries(
            Map.entry("言", "java.lang.String"),
            Map.entry("物", "java.lang.Object"),
            Map.entry("可拋物", "java.lang.Throwable"),
            Map.entry("異常", "java.lang.Exception"),
            Map.entry("運行異常", "java.lang.RuntimeException"),
            Map.entry("算術異常", "java.lang.ArithmeticException"),
            Map.entry("非法引數異常", "java.lang.IllegalArgumentException"),
            Map.entry("非法狀態異常", "java.lang.IllegalStateException"),
            Map.entry("空指標異常", "java.lang.NullPointerException"),
            Map.entry("越界異常", "java.lang.IndexOutOfBoundsException"),
            Map.entry("入出異常", "java.io.IOException"),
            Map.entry("檔案未尋異常", "java.io.FileNotFoundException"),
            Map.entry("數格異常", "java.lang.NumberFormatException"),
            Map.entry("中斷異常", "java.lang.InterruptedException")
    );

    // Kanji stdlib classes in wenyanj.std
    private static final Set<String> STD_CLASSES = Set.of(
            "標準", "文", "文構", "列", "寫像", "集", "佇列", "棧", "擇", "對",
            "算學", "亂數器", "檔案", "時刻", "正規", "執行緒", "陣工具",
            "可比", "可運行", "判", "映", "受"
    );

    // Kanji method aliases on direct JDK classes
    private static final Map<String, Map<String, String>> JDK_METHOD_ALIASES = Map.of(
            "java.lang.String", Map.ofEntries(
                    Map.entry("長", "length"),
                    Map.entry("空否", "isEmpty"),
                    Map.entry("含", "contains"),
                    Map.entry("截", "substring"),
                    Map.entry("始於", "startsWith"),
                    Map.entry("終於", "endsWith"),
                    Map.entry("尋", "indexOf"),
                    Map.entry("替", "replace"),
                    Map.entry("去白", "strip"),
                    Map.entry("大寫", "toUpperCase"),
                    Map.entry("小寫", "toLowerCase"),
                    Map.entry("字於", "charAt"),
                    Map.entry("等", "equals"),
                    Map.entry("比", "compareTo")
            ),
            "java.lang.Throwable", Map.of(
                    "訊", "getMessage",
                    "印跡", "printStackTrace"
            ),
            "java.lang.Object", Map.of(
                    "成文", "toString",
                    "等", "equals",
                    "雜湊", "hashCode"
            )
    );

    private final Map<String, TypeSymbol> symbols = new HashMap<>();
    private final Map<String, String> importedSimpleNames = new HashMap<>();
    private final String currentPackage;

    public TypeRegistry(String currentPackage) {
        this.currentPackage = currentPackage;
    }

    public void registerImport(String target) {
        if (target.endsWith(".*")) return;
        int dot = target.lastIndexOf('.');
        String simple = dot >= 0 ? target.substring(dot + 1) : target;
        importedSimpleNames.put(simple, target);
    }

    public void registerUserType(TypeSymbol sym) {
        symbols.put(sym.qualifiedName, sym);
    }

    public boolean isKnownTypeName(String name, Map<String, WType.TypeVarType> typeVars) {
        if (PRIMITIVE_ALIASES.containsKey(name)) return true;
        if (typeVars.containsKey(name)) return true;
        String qname = resolveQualifiedName(name);
        return getTypeSymbol(qname) != null;
    }

    public String resolveQualifiedName(String name) {
        if (JDK_ALIASES.containsKey(name)) return JDK_ALIASES.get(name);
        if (STD_CLASSES.contains(name)) return "wenyanj.std." + name;
        if (symbols.containsKey(name)) return name;
        if (currentPackage != null && symbols.containsKey(currentPackage + "." + name)) {
            return currentPackage + "." + name;
        }
        if (importedSimpleNames.containsKey(name)) return importedSimpleNames.get(name);
        // Check java.lang.<name> or direct FQN
        if (!name.contains(".")) {
            try {
                Class.forName("java.lang." + name);
                return "java.lang." + name;
            } catch (ClassNotFoundException ignored) {}
        }
        return name;
    }

    public WType resolveTypeRef(TypeRef ref, Map<String, WType.TypeVarType> typeVars) {
        return switch (ref) {
            case TypeRef.ArrayType at -> new WType.ArrayType(resolveTypeRef(at.elementType(), typeVars));
            case TypeRef.WildcardType wt -> new WType.WildcardType(
                    switch (wt.kind()) {
                        case UNBOUNDED -> WType.WildcardKind.UNBOUNDED;
                        case EXTENDS -> WType.WildcardKind.EXTENDS;
                        case SUPER -> WType.WildcardKind.SUPER;
                    },
                    wt.bound() == null ? null : resolveTypeRef(wt.bound(), typeVars)
            );
            case TypeRef.NamedType nt -> {
                if (PRIMITIVE_ALIASES.containsKey(nt.name())) {
                    yield PRIMITIVE_ALIASES.get(nt.name());
                }
                if (typeVars.containsKey(nt.name())) {
                    yield typeVars.get(nt.name());
                }
                String qname = resolveQualifiedName(nt.name());
                List<WType> args = nt.typeArgs().stream()
                        .map(a -> {
                            WType t = resolveTypeRef(a, typeVars);
                            return t.isPrimitive() ? t.boxed() : t;
                        })
                        .toList();
                yield new WType.ClassType(qname, args);
            }
        };
    }

    public TypeSymbol getTypeSymbol(String qualifiedName) {
        if (symbols.containsKey(qualifiedName)) {
            return symbols.get(qualifiedName);
        }
        // Try loading from JVM classpath via reflection
        try {
            Class<?> clazz = Class.forName(qualifiedName);
            TypeSymbol sym = buildSymbolFromReflection(clazz);
            symbols.put(qualifiedName, sym);
            return sym;
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    private TypeSymbol buildSymbolFromReflection(Class<?> clazz) {
        TypeKind kind;
        if (clazz.isInterface()) kind = TypeKind.INTERFACE;
        else if (clazz.isEnum()) kind = TypeKind.ENUM;
        else if (java.lang.reflect.Modifier.isAbstract(clazz.getModifiers())) kind = TypeKind.ABSTRACT_CLASS;
        else kind = TypeKind.CLASS;

        List<String> tpNames = new ArrayList<>();
        for (TypeVariable<?> tv : clazz.getTypeParameters()) {
            tpNames.add(tv.getName());
        }
        TypeSymbol sym = new TypeSymbol(clazz.getName(), kind, tpNames);

        if (clazz.getGenericSuperclass() != null) {
            sym.superClass = fromReflectType(clazz.getGenericSuperclass());
        }
        for (Type iface : clazz.getGenericInterfaces()) {
            sym.interfaces.add(fromReflectType(iface));
        }

        // Public fields
        for (Field f : clazz.getFields()) {
            Set<Modifier> fMods = new HashSet<>();
            int m = f.getModifiers();
            if (java.lang.reflect.Modifier.isPublic(m)) fMods.add(Modifier.PUBLIC);
            if (java.lang.reflect.Modifier.isStatic(m)) fMods.add(Modifier.STATIC);
            if (java.lang.reflect.Modifier.isFinal(m)) fMods.add(Modifier.FINAL);
            sym.fields.put(f.getName(), new FieldSymbol(f.getName(), fromReflectType(f.getGenericType()), fMods, true));
        }

        // Public constructors
        for (Constructor<?> c : clazz.getConstructors()) {
            List<WType> pTypes = new ArrayList<>();
            for (Type pt : c.getGenericParameterTypes()) {
                pTypes.add(fromReflectType(pt));
            }
            sym.constructors.add(new CtorSymbol(pTypes, c.isVarArgs()));
        }

        // Public methods
        Map<String, String> aliases = JDK_METHOD_ALIASES.getOrDefault(clazz.getName(), Map.of());
        Map<String, List<String>> reverseAliases = new HashMap<>();
        for (Map.Entry<String, String> e : aliases.entrySet()) {
            reverseAliases.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        }

        for (Method m : clazz.getMethods()) {
            List<String> mTp = new ArrayList<>();
            for (TypeVariable<?> tv : m.getTypeParameters()) {
                mTp.add(tv.getName());
            }
            List<WType> pTypes = new ArrayList<>();
            for (Type pt : m.getGenericParameterTypes()) {
                pTypes.add(fromReflectType(pt));
            }
            WType ret = fromReflectType(m.getGenericReturnType());
            boolean isStatic = java.lang.reflect.Modifier.isStatic(m.getModifiers());
            boolean isAbs = java.lang.reflect.Modifier.isAbstract(m.getModifiers());
            MethodSymbol ms = new MethodSymbol(m.getName(), m.getName(), mTp, pTypes, ret, isStatic, isAbs, m.isVarArgs());
            sym.addMethod(ms);

            // Also register Kanji method aliases!
            for (String kanjiAlias : reverseAliases.getOrDefault(m.getName(), List.of())) {
                sym.addMethod(new MethodSymbol(kanjiAlias, m.getName(), mTp, pTypes, ret, isStatic, isAbs, m.isVarArgs()));
            }
        }
        return sym;
    }

    private WType fromReflectType(Type t) {
        if (t instanceof Class<?> c) {
            if (c == void.class) return WType.VoidType.INSTANCE;
            if (c == int.class) return WType.PrimitiveType.INT;
            if (c == long.class) return WType.PrimitiveType.LONG;
            if (c == double.class) return WType.PrimitiveType.DOUBLE;
            if (c == float.class) return WType.PrimitiveType.FLOAT;
            if (c == boolean.class) return WType.PrimitiveType.BOOLEAN;
            if (c == char.class) return WType.PrimitiveType.CHAR;
            if (c == byte.class) return WType.PrimitiveType.BYTE;
            if (c == short.class) return WType.PrimitiveType.SHORT;
            if (c.isArray()) return new WType.ArrayType(fromReflectType(c.getComponentType()));
            return new WType.ClassType(c.getName(), List.of());
        }
        if (t instanceof ParameterizedType pt) {
            Class<?> raw = (Class<?>) pt.getRawType();
            List<WType> args = new ArrayList<>();
            for (Type a : pt.getActualTypeArguments()) {
                args.add(fromReflectType(a));
            }
            return new WType.ClassType(raw.getName(), args);
        }
        if (t instanceof TypeVariable<?> tv) {
            List<WType> bounds = new ArrayList<>();
            for (Type b : tv.getBounds()) {
                bounds.add(fromReflectType(b));
            }
            return new WType.TypeVarType(tv.getName(), bounds);
        }
        if (t instanceof GenericArrayType gat) {
            return new WType.ArrayType(fromReflectType(gat.getGenericComponentType()));
        }
        if (t instanceof java.lang.reflect.WildcardType wt) {
            if (wt.getLowerBounds().length > 0) {
                return new WType.WildcardType(WType.WildcardKind.SUPER, fromReflectType(wt.getLowerBounds()[0]));
            }
            if (wt.getUpperBounds().length > 0 && wt.getUpperBounds()[0] != Object.class) {
                return new WType.WildcardType(WType.WildcardKind.EXTENDS, fromReflectType(wt.getUpperBounds()[0]));
            }
            return new WType.WildcardType(WType.WildcardKind.UNBOUNDED, null);
        }
        return WType.ClassType.OBJECT;
    }

    /**
     * 檢查 source 型別是否可賦值予 target 型別（Java 等級嚴格靜態型別相容性規則）。
     */
    public boolean isAssignable(WType target, WType source) {
        if (target.equals(source)) return true;
        if (target.isVoid() || source.isVoid()) return false;

        // Null is assignable to any reference type, never to primitives
        if (source instanceof WType.NullType) {
            return target.isReference();
        }

        // Primitive <-> Primitive (widening only)
        if (target instanceof WType.PrimitiveType tp && source instanceof WType.PrimitiveType sp) {
            return sp.canWidenTo(tp);
        }

        // Autoboxing: Primitive -> Boxed or Object
        if (source instanceof WType.PrimitiveType sp && target instanceof WType.ClassType) {
            return isAssignable(target, sp.boxed());
        }

        // Auto-unboxing: Boxed -> Primitive (with widening)
        if (target instanceof WType.PrimitiveType tp && source instanceof WType.ClassType sc) {
            WType.PrimitiveType unboxed = sc.unboxed();
            return unboxed != null && unboxed.canWidenTo(tp);
        }

        // TypeVar equality (handles recursive F-bounded generics like <T extends Comparable<T>>)
        if (target instanceof WType.TypeVarType tv && source instanceof WType.TypeVarType sv
                && tv.name().equals(sv.name())) {
            return true;
        }

        // TypeVar on source side -> check erasure / upper bounds
        if (source instanceof WType.TypeVarType sv) {
            if (target instanceof WType.ClassType tc && "java.lang.Object".equals(tc.qualifiedName())) {
                return true;
            }
            for (WType b : sv.upperBounds()) {
                if (isAssignable(target, b)) return true;
            }
            return false;
        }

        // Array subtyping (Java covariant reference arrays, invariant primitive arrays)
        if (target instanceof WType.ArrayType ta && source instanceof WType.ArrayType sa) {
            if (ta.elementType().isPrimitive() || sa.elementType().isPrimitive()) {
                return ta.elementType().equals(sa.elementType());
            }
            return isAssignable(ta.elementType(), sa.elementType());
        }
        if (source instanceof WType.ArrayType && target instanceof WType.ClassType tc) {
            return "java.lang.Object".equals(tc.qualifiedName())
                    || "java.lang.Cloneable".equals(tc.qualifiedName())
                    || "java.io.Serializable".equals(tc.qualifiedName());
        }

        // Class / Interface subtyping with generics
        if (target instanceof WType.ClassType tc && source instanceof WType.ClassType sc) {
            if ("java.lang.Object".equals(tc.qualifiedName())) return true;
            return isClassSubtype(tc, sc, new HashSet<>());
        }

        // Wildcard target matching
        if (target instanceof WType.WildcardType wt) {
            return switch (wt.kind()) {
                case UNBOUNDED -> true;
                case EXTENDS -> isAssignable(wt.bound(), source);
                case SUPER -> isAssignable(source, wt.bound());
            };
        }

        return false;
    }

    private boolean isClassSubtype(WType.ClassType target, WType.ClassType source, Set<String> visited) {
        if (!visited.add(source.qualifiedName())) return false;

        if (target.qualifiedName().equals(source.qualifiedName())) {
            // Check generic arguments (Java invariant unless raw or wildcard!)
            if (target.typeArgs().isEmpty() || source.typeArgs().isEmpty()) {
                return true; // raw compatibility
            }
            if (target.typeArgs().size() != source.typeArgs().size()) return false;
            for (int i = 0; i < target.typeArgs().size(); i++) {
                WType ta = target.typeArgs().get(i);
                WType sa = source.typeArgs().get(i);
                if (ta instanceof WType.WildcardType) {
                    if (!isAssignable(ta, sa)) return false;
                } else if (!ta.equals(sa)) {
                    return false;
                }
            }
            return true;
        }

        TypeSymbol sym = getTypeSymbol(source.qualifiedName());
        if (sym == null) return false;
        Map<String, WType> subst = buildSubstitution(sym, source);

        if (sym.superClass instanceof WType.ClassType scSuper) {
            WType.ClassType inst = (WType.ClassType) WType.substitute(scSuper, subst);
            if (isClassSubtype(target, inst, visited)) return true;
        }
        for (WType iface : sym.interfaces) {
            if (iface instanceof WType.ClassType scIface) {
                WType.ClassType inst = (WType.ClassType) WType.substitute(scIface, subst);
                if (isClassSubtype(target, inst, visited)) return true;
            }
        }
        return false;
    }

    public Map<String, WType> buildSubstitution(TypeSymbol sym, WType.ClassType instance) {
        Map<String, WType> subst = new HashMap<>();
        int n = Math.min(sym.typeParamNames.size(), instance.typeArgs().size());
        for (int i = 0; i < n; i++) {
            subst.put(sym.typeParamNames.get(i), instance.typeArgs().get(i));
        }
        return subst;
    }

    /**
     * 在型別（含其父類與介面）中查找所有指定名稱之方法，並套用泛型型別替換。
     */
    public List<MethodSymbol> lookupMethods(WType.ClassType receiverType, String methodName) {
        List<MethodSymbol> result = new ArrayList<>();
        collectMethods(receiverType, methodName, result, new HashSet<>());
        // Also check java.lang.Object methods for Kanji aliases (成文/等/雜湊)
        if (!"java.lang.Object".equals(receiverType.qualifiedName())) {
            collectMethods(WType.ClassType.OBJECT, methodName, result, new HashSet<>());
        }
        return result;
    }

    private void collectMethods(WType.ClassType type, String methodName, List<MethodSymbol> out, Set<String> visited) {
        if (!visited.add(type.qualifiedName())) return;
        TypeSymbol sym = getTypeSymbol(type.qualifiedName());
        if (sym == null) return;
        Map<String, WType> subst = buildSubstitution(sym, type);

        for (MethodSymbol m : sym.methods.getOrDefault(methodName, List.of())) {
            List<WType> pTypes = m.paramTypes().stream().map(pt -> WType.substitute(pt, subst)).toList();
            WType ret = WType.substitute(m.returnType(), subst);
            out.add(new MethodSymbol(m.name(), m.javaName(), m.typeParamNames(), pTypes, ret, m.isStatic(), m.isAbstract(), m.isVarArgs()));
        }
        if (sym.superClass instanceof WType.ClassType sc) {
            collectMethods((WType.ClassType) WType.substitute(sc, subst), methodName, out, visited);
        }
        for (WType iface : sym.interfaces) {
            if (iface instanceof WType.ClassType ic) {
                collectMethods((WType.ClassType) WType.substitute(ic, subst), methodName, out, visited);
            }
        }
    }

    public FieldSymbol lookupField(WType.ClassType receiverType, String fieldName) {
        return lookupFieldRecursive(receiverType, fieldName, new HashSet<>());
    }

    private FieldSymbol lookupFieldRecursive(WType.ClassType type, String fieldName, Set<String> visited) {
        if (!visited.add(type.qualifiedName())) return null;
        TypeSymbol sym = getTypeSymbol(type.qualifiedName());
        if (sym == null) return null;
        Map<String, WType> subst = buildSubstitution(sym, type);

        FieldSymbol f = sym.fields.get(fieldName);
        if (f != null) {
            return new FieldSymbol(f.name(), WType.substitute(f.type(), subst), f.modifiers(), f.initialized());
        }
        if (sym.superClass instanceof WType.ClassType sc) {
            FieldSymbol found = lookupFieldRecursive((WType.ClassType) WType.substitute(sc, subst), fieldName, visited);
            if (found != null) return found;
        }
        for (WType iface : sym.interfaces) {
            if (iface instanceof WType.ClassType ic) {
                FieldSymbol found = lookupFieldRecursive((WType.ClassType) WType.substitute(ic, subst), fieldName, visited);
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * 找出 Iterable<T> 的元素型別 T（用於 `凡「列」中之「元」`）。
     */
    public WType resolveIterableElementType(WType type) {
        if (type instanceof WType.ArrayType at) {
            return at.elementType();
        }
        if (type instanceof WType.ClassType ct) {
            return findIterableArg(ct, new HashSet<>());
        }
        return null;
    }

    private WType findIterableArg(WType.ClassType type, Set<String> visited) {
        if (!visited.add(type.qualifiedName())) return null;
        if ("java.lang.Iterable".equals(type.qualifiedName())) {
            return type.typeArgs().isEmpty() ? WType.ClassType.OBJECT : type.typeArgs().getFirst();
        }
        TypeSymbol sym = getTypeSymbol(type.qualifiedName());
        if (sym == null) return null;
        Map<String, WType> subst = buildSubstitution(sym, type);
        for (WType iface : sym.interfaces) {
            if (iface instanceof WType.ClassType ic) {
                WType res = findIterableArg((WType.ClassType) WType.substitute(ic, subst), visited);
                if (res != null) return res;
            }
        }
        if (sym.superClass instanceof WType.ClassType sc) {
            return findIterableArg((WType.ClassType) WType.substitute(sc, subst), visited);
        }
        return null;
    }

    /**
     * 判斷型別是否為單一抽象方法函數式介面，若然則回傳該方法符號（用於 `匿術` Lambda 型別推論）。
     */
    public MethodSymbol findFunctionalInterfaceMethod(WType type) {
        if (!(type instanceof WType.ClassType ct)) return null;
        TypeSymbol sym = getTypeSymbol(ct.qualifiedName());
        if (sym == null || sym.kind != TypeKind.INTERFACE) return null;
        Map<String, WType> subst = buildSubstitution(sym, ct);

        // Find abstract methods directly declared on this interface (excluding java.lang.Object methods per JLS §9.8)
        List<MethodSymbol> abstracts = new ArrayList<>();
        for (List<MethodSymbol> list : sym.methods.values()) {
            for (MethodSymbol m : list) {
                if (m.isAbstract() && m.name().equals(m.javaName()) && !isObjectContractMethod(m)) {
                    List<WType> pTypes = m.paramTypes().stream().map(pt -> WType.substitute(pt, subst)).toList();
                    WType ret = WType.substitute(m.returnType(), subst);
                    abstracts.add(new MethodSymbol(m.name(), m.javaName(), m.typeParamNames(), pTypes, ret, false, true, m.isVarArgs()));
                }
            }
        }
        if (abstracts.size() == 1) {
            return abstracts.getFirst();
        }
        return null;
    }

    private boolean isObjectContractMethod(MethodSymbol m) {
        return ("equals".equals(m.javaName()) && m.paramTypes().size() == 1)
                || ("hashCode".equals(m.javaName()) && m.paramTypes().isEmpty())
                || ("toString".equals(m.javaName()) && m.paramTypes().isEmpty());
    }

    public List<MethodSymbol> collectAllAbstractMethods(WType.ClassType type) {
        Map<String, MethodSymbol> abstractMap = new LinkedHashMap<>();
        Set<String> implementedKeys = new HashSet<>();
        collectContractMethods(type, abstractMap, implementedKeys, new HashSet<>());
        List<MethodSymbol> missing = new ArrayList<>();
        for (Map.Entry<String, MethodSymbol> e : abstractMap.entrySet()) {
            if (!implementedKeys.contains(e.getKey())) {
                missing.add(e.getValue());
            }
        }
        return missing;
    }

    private void collectContractMethods(
            WType.ClassType type,
            Map<String, MethodSymbol> abstractMap,
            Set<String> implementedKeys,
            Set<String> visited
    ) {
        if (!visited.add(type.qualifiedName())) return;
        TypeSymbol sym = getTypeSymbol(type.qualifiedName());
        if (sym == null) return;
        Map<String, WType> subst = buildSubstitution(sym, type);

        for (List<MethodSymbol> list : sym.methods.values()) {
            for (MethodSymbol m : list) {
                if (m.isStatic()) continue;
                String sigKey = m.javaName() + "/" + m.paramTypes().size();
                if (m.isAbstract()) {
                    abstractMap.putIfAbsent(sigKey, m);
                } else {
                    implementedKeys.add(sigKey);
                }
            }
        }
        if (sym.superClass instanceof WType.ClassType sc) {
            collectContractMethods((WType.ClassType) WType.substitute(sc, subst), abstractMap, implementedKeys, visited);
        }
        for (WType iface : sym.interfaces) {
            if (iface instanceof WType.ClassType ic) {
                collectContractMethods((WType.ClassType) WType.substitute(ic, subst), abstractMap, implementedKeys, visited);
            }
        }
    }
}
