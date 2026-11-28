package org.clyze.doop.soot;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.clyze.doop.common.Database;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.signature.SignatureReader;
import org.objectweb.asm.signature.SignatureVisitor;
import soot.Scene;
import soot.SootClass;
import soot.SootField;
import soot.SootMethod;
import soot.tagkit.Host;
import soot.tagkit.SignatureTag;
import soot.tagkit.Tag;

import static org.clyze.doop.common.PredicateFile.*;

/**
 * Facts for the declared generic types of classes, fields and methods, from their
 * class-file Signature attributes (JVMS 4.7.9.1).
 *
 * A type is written as an id that is its source-like text:
 * <ul>
 * <li>a class without type arguments, an array of one, or a primitive: its Doop
 *     type name ("java.lang.String", "int[]");</li>
 * <li>a parameterized type: "java.util.Map&lt;java.lang.String,java.util.List&lt;E@java.util.List&gt;&gt;",
 *     with a ParameterizedType fact (its raw type) and a ParameterizedType-Argument
 *     fact per argument;</li>
 * <li>a type variable: "Name@Declarer", where the declarer is the class or method
 *     that declares it (a TypeParameter fact), or "Name@?" when no enclosing
 *     declaration is found;</li>
 * <li>a wildcard: "?", "? extends B" or "? super B" (WildcardType);</li>
 * <li>an array of a generic type: "C[]" (GenericArrayType).</li>
 * </ul>
 * For an inner class of a parameterized type ("Outer&lt;A&gt;$Inner&lt;B&gt;"), the arguments
 * written are the inner class's own; the owner's are part of the id.
 *
 * Method parameter types are written only when the signature lists as many
 * parameters as the descriptor: javac leaves out synthetic and mandated ones (an
 * inner class constructor's outer instance, an enum constructor's name and
 * ordinal), and which ones it left out is not recorded.
 */
class GenericSignatureFacts {
    private final Database _db;
    private final Representation _rep;

    GenericSignatureFacts(Database db, Representation rep) {
        _db = db;
        _rep = rep;
    }

    // ---- Type trees ----

    private interface TypeNode {}

    private static final class Plain implements TypeNode {
        final String name;
        Plain(String name) { this.name = name; }
    }

    private static final class VarNode implements TypeNode {
        final String name;
        VarNode(String name) { this.name = name; }
    }

    private static final class ArrayNode implements TypeNode {
        final TypeNode component;
        ArrayNode(TypeNode component) { this.component = component; }
    }

    private static final class WildcardNode implements TypeNode {
        final String kind;      // "unbounded", "extends", "super"
        final TypeNode bound;   // null when unbounded
        WildcardNode(String kind, TypeNode bound) { this.kind = kind; this.bound = bound; }
    }

    /** A class type: its own simple segment and arguments, after its owners'. */
    private static final class ClassNode implements TypeNode {
        final ClassNode owner;  // the enclosing class segment, for "Outer<A>$Inner"
        final String segment;   // the binary name for the outermost, the simple name after '$' otherwise
        final List<TypeNode> args = new ArrayList<>();
        ClassNode(ClassNode owner, String segment) { this.owner = owner; this.segment = segment; }
        String raw() { return owner == null ? segment : owner.raw() + "$" + segment; }
        boolean parameterized() { return !args.isEmpty() || (owner != null && owner.parameterized()); }
    }

    /** Builds one type signature's tree and passes it to the sink when it is complete. */
    private static final class TypeBuilder extends SignatureVisitor {
        private final Consumer<TypeNode> sink;
        private int arrays = 0;
        private ClassNode current;

        TypeBuilder(Consumer<TypeNode> sink) {
            super(Opcodes.ASM9);
            this.sink = sink;
        }

        private void emit(TypeNode n) {
            for (int i = 0; i < arrays; i++)
                n = new ArrayNode(n);
            sink.accept(n);
        }

        @Override public SignatureVisitor visitArrayType() { arrays++; return this; }
        @Override public void visitBaseType(char descriptor) {
            emit(new Plain(org.objectweb.asm.Type.getType(String.valueOf(descriptor)).getClassName()));
        }
        @Override public void visitTypeVariable(String name) { emit(new VarNode(name)); }
        @Override public void visitClassType(String name) { current = new ClassNode(null, name.replace('/', '.')); }
        @Override public void visitInnerClassType(String name) { current = new ClassNode(current, name); }
        @Override public void visitTypeArgument() { current.args.add(new WildcardNode("unbounded", null)); }
        @Override public SignatureVisitor visitTypeArgument(char wildcard) {
            final ClassNode argOwner = current;
            final String kind = wildcard == SignatureVisitor.EXTENDS ? "extends"
                              : wildcard == SignatureVisitor.SUPER ? "super" : null;
            return new TypeBuilder(n -> argOwner.args.add(kind == null ? n : new WildcardNode(kind, n)));
        }
        @Override public void visitEnd() { emit(current); }
    }

    /** The formal type parameters of a class or method signature, with their bounds. */
    private static final class Formal {
        final String name;
        final List<TypeNode> bounds = new ArrayList<>();
        Formal(String name) { this.name = name; }
    }

    /** Collects a class or method signature: formals, supertypes or parameters/return. */
    private static final class DeclBuilder extends SignatureVisitor {
        final List<Formal> formals = new ArrayList<>();
        final List<TypeNode> supertypes = new ArrayList<>();
        final List<TypeNode> params = new ArrayList<>();
        TypeNode returnType = null;

        DeclBuilder() { super(Opcodes.ASM9); }

        @Override public void visitFormalTypeParameter(String name) { formals.add(new Formal(name)); }
        @Override public SignatureVisitor visitClassBound() { return boundOfLast(); }
        @Override public SignatureVisitor visitInterfaceBound() { return boundOfLast(); }
        private SignatureVisitor boundOfLast() {
            final Formal f = formals.get(formals.size() - 1);
            return new TypeBuilder(f.bounds::add);
        }
        @Override public SignatureVisitor visitSuperclass() { return new TypeBuilder(supertypes::add); }
        @Override public SignatureVisitor visitInterface() { return new TypeBuilder(supertypes::add); }
        @Override public SignatureVisitor visitParameterType() { return new TypeBuilder(params::add); }
        @Override public SignatureVisitor visitReturnType() { return new TypeBuilder(n -> returnType = n); }
        @Override public SignatureVisitor visitExceptionType() { return new TypeBuilder(n -> {}); }
    }

    // ---- Scopes: which declaration a type variable name refers to ----

    /** Type variables in scope: a method's, then its class's, then enclosing classes'. */
    private static final class Scope {
        final String declarer;
        final List<String> names;
        final Scope parent;
        Scope(String declarer, List<String> names, Scope parent) {
            this.declarer = declarer; this.names = names; this.parent = parent;
        }
        String resolve(String name) {
            for (Scope s = this; s != null; s = s.parent)
                if (s.names.contains(name))
                    return name + "@" + s.declarer;
            return name + "@?";
        }
    }

    private static String signatureOf(Host h) {
        Tag tag = h.getTag(SignatureTag.NAME);
        return (tag instanceof SignatureTag) ? ((SignatureTag) tag).getSignature() : null;
    }

    private static DeclBuilder parseDecl(String sig) {
        DeclBuilder d = new DeclBuilder();
        new SignatureReader(sig).accept(d);
        return d;
    }

    private static List<String> names(List<Formal> formals) {
        List<String> names = new ArrayList<>(formals.size());
        for (Formal f : formals)
            names.add(f.name);
        return names;
    }

    /**
     * The scope of a class: its own type parameters, then those of the classes
     * enclosing it by name (Outer$Inner). A static nested class cannot use its
     * owner's type variables, so javac never names them in its signatures.
     */
    private static Scope classScope(SootClass c) {
        String name = c.getName();
        List<String> chain = new ArrayList<>();
        chain.add(name);
        for (int i = name.lastIndexOf('$'); i > 0; i = name.lastIndexOf('$', i - 1))
            chain.add(name.substring(0, i));
        Scope scope = null;
        for (int k = chain.size() - 1; k >= 0; k--) {
            String n = chain.get(k);
            SootClass sc = (k == 0) ? c : Scene.v().getSootClassUnsafe(n, false);
            List<String> formals = new ArrayList<>();
            String sig = (sc == null) ? null : signatureOf(sc);
            if (sig != null) {
                try {
                    formals = names(parseDecl(sig).formals);
                } catch (RuntimeException ex) {
                    // A malformed owner signature: its variables are unresolved.
                }
            }
            scope = new Scope(n, formals, scope);
        }
        return scope;
    }

    // ---- Writing ----

    /** Writes the facts of a type tree's nodes and returns its id. */
    private String write(TypeNode n, Scope scope) {
        if (n instanceof Plain)
            return ((Plain) n).name;
        if (n instanceof VarNode)
            return scope.resolve(((VarNode) n).name);
        if (n instanceof ArrayNode) {
            TypeNode component = ((ArrayNode) n).component;
            String componentId = write(component, scope);
            String id = componentId + "[]";
            if (isGeneric(component))
                _db.add(GENERIC_ARRAY_TYPE, id, componentId);
            return id;
        }
        if (n instanceof WildcardNode) {
            WildcardNode w = (WildcardNode) n;
            if (w.bound == null) {
                _db.add(WILDCARD_TYPE, "?", "extends", "java.lang.Object");
                return "?";
            }
            String boundId = write(w.bound, scope);
            String id = "? " + w.kind + " " + boundId;
            _db.add(WILDCARD_TYPE, id, w.kind, boundId);
            return id;
        }
        ClassNode c = (ClassNode) n;
        String id = classId(c, scope);
        if (c.parameterized()) {
            _db.add(PARAMETERIZED_TYPE, id, c.raw());
            for (int i = 0; i < c.args.size(); i++)
                _db.add(PARAMETERIZED_TYPE_ARG, id, String.valueOf(i), write(c.args.get(i), scope));
        }
        return id;
    }

    private String classId(ClassNode c, Scope scope) {
        StringBuilder sb = new StringBuilder();
        if (c.owner != null)
            sb.append(classId(c.owner, scope)).append('$');
        sb.append(c.segment);
        if (!c.args.isEmpty()) {
            sb.append('<');
            for (int i = 0; i < c.args.size(); i++) {
                if (i > 0)
                    sb.append(',');
                sb.append(idOf(c.args.get(i), scope));
            }
            sb.append('>');
        }
        return sb.toString();
    }

    /** The id of a type tree, without writing facts (the caller writes them). */
    private String idOf(TypeNode n, Scope scope) {
        if (n instanceof Plain)
            return ((Plain) n).name;
        if (n instanceof VarNode)
            return scope.resolve(((VarNode) n).name);
        if (n instanceof ArrayNode)
            return idOf(((ArrayNode) n).component, scope) + "[]";
        if (n instanceof WildcardNode) {
            WildcardNode w = (WildcardNode) n;
            return w.bound == null ? "?" : "? " + w.kind + " " + idOf(w.bound, scope);
        }
        return classId((ClassNode) n, scope);
    }

    private static boolean isGeneric(TypeNode n) {
        if (n instanceof Plain)
            return false;
        if (n instanceof ArrayNode)
            return isGeneric(((ArrayNode) n).component);
        if (n instanceof ClassNode)
            return ((ClassNode) n).parameterized();
        return true;
    }

    private void writeFormals(List<Formal> formals, Scope scope) {
        for (int i = 0; i < formals.size(); i++) {
            Formal f = formals.get(i);
            String tv = scope.resolve(f.name);
            _db.add(TYPE_PARAMETER, tv, scope.declarer, String.valueOf(i), f.name);
            for (int b = 0; b < f.bounds.size(); b++)
                _db.add(TYPE_PARAMETER_BOUND, tv, String.valueOf(b), write(f.bounds.get(b), scope));
        }
    }

    private static void warn(String what, String sig) {
        System.err.println("WARNING: cannot parse the generic signature of " + what + ": " + sig);
    }

    /** The class's type parameters and generic supertypes, and its fields' and methods' types. */
    void writeClass(SootClass c) {
        Scope scope = classScope(c);
        String sig = signatureOf(c);
        if (sig != null) {
            try {
                DeclBuilder d = parseDecl(sig);
                writeFormals(d.formals, scope);
                for (TypeNode s : d.supertypes) {
                    String id = write(s, scope);
                    String raw = (s instanceof ClassNode) ? ((ClassNode) s).raw() : id;
                    _db.add(CLASS_SIGNATURE_SUPERTYPE, c.getName(), raw, id);
                }
            } catch (RuntimeException ex) {
                warn(c.getName(), sig);
            }
        }
        for (SootField f : c.getFields())
            writeField(f, scope);
        for (SootMethod m : new ArrayList<>(c.getMethods()))
            writeMethod(m, scope);
    }

    private void writeField(SootField f, Scope scope) {
        String sig = signatureOf(f);
        if (sig == null)
            return;
        try {
            TypeNode[] type = new TypeNode[1];
            new SignatureReader(sig).acceptType(new TypeBuilder(n -> type[0] = n));
            if (type[0] != null)
                _db.add(FIELD_SIGNATURE_TYPE, _rep.signature(f), write(type[0], scope));
        } catch (RuntimeException ex) {
            warn(_rep.signature(f), sig);
        }
    }

    private void writeMethod(SootMethod m, Scope classScope) {
        String sig = signatureOf(m);
        if (sig == null)
            return;
        String methodId = _rep.signature(m);
        try {
            DeclBuilder d = parseDecl(sig);
            Scope scope = d.formals.isEmpty() ? classScope : new Scope(methodId, names(d.formals), classScope);
            writeFormals(d.formals, scope);
            if (d.returnType != null)
                _db.add(METHOD_SIGNATURE_RETURN, methodId, write(d.returnType, scope));
            if (d.params.size() == m.getParameterCount())
                for (int i = 0; i < d.params.size(); i++)
                    _db.add(METHOD_SIGNATURE_PARAM, methodId, String.valueOf(i), write(d.params.get(i), scope));
        } catch (RuntimeException ex) {
            warn(methodId, sig);
        }
    }
}
