package org.clyze.doop.soot;

import com.google.common.collect.Lists;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.clyze.doop.common.BasicJavaSupport;
import org.clyze.doop.common.Database;
import org.clyze.doop.common.InstrInfo;
import org.clyze.doop.common.JavaFactWriter;
import org.clyze.doop.common.ParameterNames;
import org.clyze.doop.common.Phantoms;
import org.clyze.doop.common.PredicateFile;
import org.clyze.doop.common.SessionCounter;
import org.clyze.utils.TypeUtils;
import soot.ArrayType;
import soot.BooleanType;
import soot.Local;
import soot.NullType;
import soot.PrimType;
import soot.RefType;
import soot.Scene;
import soot.SootClass;
import soot.SootField;
import soot.SootMethod;
import soot.SootMethodInterface;
import soot.SootMethodRef;
import soot.Trap;
import soot.Type;
import soot.Unit;
import soot.Value;
import soot.VoidType;
import soot.jimple.AddExpr;
import soot.jimple.AndExpr;
import soot.jimple.ArithmeticConstant;
import soot.jimple.AssignStmt;
import soot.jimple.BinopExpr;
import soot.jimple.CaughtExceptionRef;
import soot.jimple.ClassConstant;
import soot.jimple.CmpExpr;
import soot.jimple.CmpgExpr;
import soot.jimple.CmplExpr;
import soot.jimple.ConditionExpr;
import soot.jimple.Constant;
import soot.jimple.DivExpr;
import soot.jimple.DynamicInvokeExpr;
import soot.jimple.EqExpr;
import soot.jimple.GeExpr;
import soot.jimple.GotoStmt;
import soot.jimple.GtExpr;
import soot.jimple.IdentityStmt;
import soot.jimple.IfStmt;
import soot.jimple.InstanceInvokeExpr;
import soot.jimple.IntConstant;
import soot.jimple.InterfaceInvokeExpr;
import soot.jimple.InvokeExpr;
import soot.jimple.LeExpr;
import soot.jimple.LengthExpr;
import soot.jimple.LongConstant;
import soot.jimple.LookupSwitchStmt;
import soot.jimple.LtExpr;
import soot.jimple.MethodHandle;
import soot.jimple.MulExpr;
import soot.jimple.NeExpr;
import soot.jimple.NegExpr;
import soot.jimple.NewArrayExpr;
import soot.jimple.NewMultiArrayExpr;
import soot.jimple.NullConstant;
import soot.jimple.NumericConstant;
import soot.jimple.OrExpr;
import soot.jimple.ParameterRef;
import soot.jimple.RemExpr;
import soot.jimple.ShlExpr;
import soot.jimple.ShrExpr;
import soot.jimple.SpecialInvokeExpr;
import soot.jimple.StaticInvokeExpr;
import soot.jimple.Stmt;
import soot.jimple.StringConstant;
import soot.jimple.SubExpr;
import soot.jimple.TableSwitchStmt;
import soot.jimple.UnopExpr;
import soot.jimple.UshrExpr;
import soot.jimple.VirtualInvokeExpr;
import soot.jimple.XorExpr;
import soot.jimple.internal.JimpleLocal;
import soot.jimple.toolkits.typing.fast.BottomType;
import soot.shimple.PhiExpr;
import soot.tagkit.AnnotationAnnotationElem;
import soot.tagkit.AnnotationArrayElem;
import soot.tagkit.AnnotationBooleanElem;
import soot.tagkit.AnnotationClassElem;
import soot.tagkit.AnnotationDoubleElem;
import soot.tagkit.AnnotationElem;
import soot.tagkit.AnnotationEnumElem;
import soot.tagkit.AnnotationFloatElem;
import soot.tagkit.AnnotationIntElem;
import soot.tagkit.AnnotationLongElem;
import soot.tagkit.AnnotationStringElem;
import soot.tagkit.AnnotationConstants;
import soot.tagkit.AnnotationTag;
import soot.tagkit.ConstantValueTag;
import soot.tagkit.EnclosingMethodTag;
import soot.tagkit.Host;
import soot.tagkit.InnerClassTag;
import soot.tagkit.SignatureTag;
import soot.tagkit.DoubleConstantValueTag;
import soot.tagkit.FloatConstantValueTag;
import soot.tagkit.IntegerConstantValueTag;
import soot.tagkit.LineNumberTag;
import soot.tagkit.LongConstantValueTag;
import soot.tagkit.StringConstantValueTag;
import soot.tagkit.Tag;
import soot.tagkit.VisibilityAnnotationTag;
import soot.tagkit.VisibilityParameterAnnotationTag;
import soot.util.backend.ASMBackendUtils;

import static org.clyze.doop.common.JavaRepresentation.methodHandleConstant;
import static org.clyze.doop.common.PredicateFile.ANDROID_ENTRY_POINT;
import static org.clyze.doop.common.PredicateFile.ANNOTATION_VALUE;
import static org.clyze.doop.common.PredicateFile.JACKEE_ANNOTATION_VALUE;
import static org.clyze.doop.common.PredicateFile.APP_CLASS;
import static org.clyze.doop.common.PredicateFile.ARRAY_ALLOC;
import static org.clyze.doop.common.PredicateFile.ARRAY_ALLOC_CONST_SIZE;
import static org.clyze.doop.common.PredicateFile.ARRAY_INSN_INDEX;
import static org.clyze.doop.common.PredicateFile.ARRAY_NUM_INDEX;
import static org.clyze.doop.common.PredicateFile.ASSIGN_CAST;
import static org.clyze.doop.common.PredicateFile.ASSIGN_CAST_NULL;
import static org.clyze.doop.common.PredicateFile.ASSIGN_CAST_NUM_CONST;
import static org.clyze.doop.common.PredicateFile.ASSIGN_HEAP_ALLOC;
import static org.clyze.doop.common.PredicateFile.ASSIGN_INSTANCE_OF;
import static org.clyze.doop.common.PredicateFile.ASSIGN_NULL;
import static org.clyze.doop.common.PredicateFile.ASSIGN_NUM_CONST;
import static org.clyze.doop.common.PredicateFile.ASSIGN_PHANTOM_INVOKE;
import static org.clyze.doop.common.PredicateFile.ASSIGN_RETURN_VALUE;
import static org.clyze.doop.common.PredicateFile.BOOTSTRAP_PARAMETER;
import static org.clyze.doop.common.PredicateFile.BREAKPOINT_STMT;
import static org.clyze.doop.common.PredicateFile.CLASS_TYPE;
import static org.clyze.doop.common.PredicateFile.DIRECT_SUPER_CLASS;
import static org.clyze.doop.common.PredicateFile.DIRECT_SUPER_IFACE;
import static org.clyze.doop.common.PredicateFile.EMPTY_ARRAY;
import static org.clyze.doop.common.PredicateFile.ENTER_MONITOR;
import static org.clyze.doop.common.PredicateFile.EXIT_MONITOR;
import static org.clyze.doop.common.PredicateFile.FIELD_ANNOTATION;
import static org.clyze.doop.common.PredicateFile.FIELD_INITIAL_VALUE;
import static org.clyze.doop.common.PredicateFile.FIELD_MODIFIER;
import static org.clyze.doop.common.PredicateFile.FIELD_SIGNATURE;
import static org.clyze.doop.common.PredicateFile.GOTO;
import static org.clyze.doop.common.PredicateFile.INTERFACE_TYPE;
import static org.clyze.doop.common.PredicateFile.LOAD_ARRAY_INDEX;
import static org.clyze.doop.common.PredicateFile.LOAD_INST_FIELD;
import static org.clyze.doop.common.PredicateFile.LOAD_STATIC_FIELD;
import static org.clyze.doop.common.PredicateFile.LOOKUP_SWITCH;
import static org.clyze.doop.common.PredicateFile.LOOKUP_SWITCH_DEFAULT;
import static org.clyze.doop.common.PredicateFile.LOOKUP_SWITCH_TARGET;
import static org.clyze.doop.common.PredicateFile.METHOD_INV_LINE;
import static org.clyze.doop.common.PredicateFile.METHOD_MODIFIER;
import static org.clyze.doop.common.PredicateFile.NATIVE_RETURN_VAR;
import static org.clyze.doop.common.PredicateFile.NORMAL_HEAP;
import static org.clyze.doop.common.PredicateFile.PARAM_ANNOTATION;
import static org.clyze.doop.common.PredicateFile.PHANTOM_BASED_METHOD;
import static org.clyze.doop.common.PredicateFile.PHANTOM_METHOD;
import static org.clyze.doop.common.PredicateFile.POLYMORPHIC_INVOCATION;
import static org.clyze.doop.common.PredicateFile.RETURN;
import static org.clyze.doop.common.PredicateFile.RETURN_VOID;
import static org.clyze.doop.common.PredicateFile.SPECIAL_METHOD_INV;
import static org.clyze.doop.common.PredicateFile.STATIC_METHOD_INV;
import static org.clyze.doop.common.PredicateFile.STORE_ARRAY_INDEX;
import static org.clyze.doop.common.PredicateFile.STORE_INST_FIELD;
import static org.clyze.doop.common.PredicateFile.STORE_STATIC_FIELD;
import static org.clyze.doop.common.PredicateFile.STRING_RAW;
import static org.clyze.doop.common.PredicateFile.TABLE_SWITCH;
import static org.clyze.doop.common.PredicateFile.TABLE_SWITCH_DEFAULT;
import static org.clyze.doop.common.PredicateFile.TABLE_SWITCH_TARGET;
import static org.clyze.doop.common.PredicateFile.THROW;
import static org.clyze.doop.common.PredicateFile.THROW_NULL;
import static org.clyze.doop.common.PredicateFile.TYPE_ANNOTATION;
import static org.clyze.doop.common.PredicateFile.TYPE_SIMPLENAME;
import static org.clyze.doop.common.PredicateFile.UNSUPPORTED_INSTRUCTION;
import static org.clyze.doop.common.PredicateFile.VAR_SIMPLENAME;
import static org.clyze.doop.common.PredicateFile.VIRTUAL_METHOD_INV;

/**
 * FactWriter determines the format of a fact and adds it to a
 * database.
 */
class FactWriter extends JavaFactWriter {
    final Representation _rep;
    private final Map<String, Type> _varTypeMap = new ConcurrentHashMap<>();
    private final Phantoms phantoms;
    private final Collection<Object> seenPhantoms = ConcurrentHashMap.newKeySet();
    private final Map<Unit, Collection<InstrInfo>> expandedPhiNodes = new ConcurrentHashMap<>();
    FactWriter(Database db, SootParameters params, Representation rep, Phantoms phantoms) {
        super(db, params);
        this._rep = rep;
        this.phantoms = phantoms;
        this.generics = new GenericSignatureFacts(db, rep);
    }

    private final GenericSignatureFacts generics;

    /** The declared generic types of a class and its members (Signature attributes). */
    void writeGenericSignatures(SootClass c) {
        generics.writeClass(c);
    }

    // Parameter names read from the class files (set before facts are written).
    private ParameterNames parameterNames;

    // Fields whose annotation values and generic type are already written.
    private final Collection<String> fieldExtrasWritten = ConcurrentHashMap.newKeySet();

    void setParameterNames(ParameterNames parameterNames) {
        this.parameterNames = parameterNames;
    }

    public String methodSig(SootMethod m, String methodRaw) {
        if (methodRaw == null)
            methodRaw = _rep.signature(m);
        return methodRaw; // hashMethodNameIfLong(methodRaw);
    }

    private static String getAnnotationType(AnnotationTag aTag) {
        return TypeUtils.raiseTypeId(aTag.getType());
    }

    String writeMethod(SootMethod m) {
        String methodRaw = _rep.signature(m);
        String methodId = methodSig(m, methodRaw);
        String arity = Integer.toString(m.getParameterCount());

        _db.add(STRING_RAW, methodId, methodRaw);
        writeMethod(methodId, _rep.simpleName(m), Representation.params(m), writeType(m.getDeclaringClass()), writeType(m.getReturnType()), ASMBackendUtils.toTypeDesc(m.makeRef()), arity);
        if (m.getTag("VisibilityAnnotationTag") != null) {
            VisibilityAnnotationTag vTag = (VisibilityAnnotationTag) m.getTag("VisibilityAnnotationTag");
            for (AnnotationTag aTag : vTag.getAnnotations()) {
                writeMethodAnnotation(methodId, getAnnotationType(aTag));
                writeAnnotationElements("method", methodId, null, aTag.getElems());
                writeAnnotationValues("method", methodId, getAnnotationType(aTag), aTag.getElems());
            }
        }
        if (m.getTag("VisibilityParameterAnnotationTag") != null) {
            VisibilityParameterAnnotationTag vTag = (VisibilityParameterAnnotationTag) m.getTag("VisibilityParameterAnnotationTag");

            ArrayList<VisibilityAnnotationTag> annList = vTag.getVisibilityAnnotations();
            for (int i = 0; i < annList.size(); i++)
                if (annList.get(i) != null)
                    for (AnnotationTag aTag : annList.get(i).getAnnotations()) {
                        String paramIdx = str(i);
                        _db.add(PARAM_ANNOTATION, methodId, paramIdx, getAnnotationType(aTag));
                        String paramId = methodId + "::parameter#" + paramIdx;
                        writeAnnotationElements("param", paramId, null, aTag.getElems());
                        writeAnnotationValues("param", paramId, getAnnotationType(aTag), aTag.getElems());
                    }

        }
        writeMethodExtras(m, methodId);
        return methodId;
    }

    /**
     * Annotation values with their annotation, parameter names and the
     * generic signature of a method.
     */
    private void writeMethodExtras(SootMethod m, String methodId) {
        for (AnnotationTag aTag : runtimeAnnotations(m))
            writeAnnotationValues("method", methodId, aTag);
        for (Tag t : m.getTags())
            if (t instanceof VisibilityParameterAnnotationTag
                && ((VisibilityParameterAnnotationTag) t).getKind() == AnnotationConstants.RUNTIME_VISIBLE) {
                List<VisibilityAnnotationTag> perParam = ((VisibilityParameterAnnotationTag) t).getVisibilityAnnotations();
                for (int i = 0; i < perParam.size(); i++)
                    if (perParam.get(i) != null && perParam.get(i).getAnnotations() != null)
                        for (AnnotationTag aTag : perParam.get(i).getAnnotations())
                            writeAnnotationValues("param", methodId + "::parameter#" + i, aTag);
            }

        if (parameterNames != null) {
            String key = ParameterNames.key(m.getDeclaringClass().getName(), m.getName(), ASMBackendUtils.toTypeDesc(m.makeRef()));
            String[] declared = parameterNames.getDeclaredNames(key);
            if (declared != null && declared.length == m.getParameterCount())
                for (int i = 0; i < declared.length; i++)
                    if (declared[i] != null && !declared[i].isEmpty())
                        writeParamName(methodId, i, declared[i]);
            String[] debug = parameterNames.getDebugNames(key);
            if (debug != null && debug.length == m.getParameterCount())
                for (int i = 0; i < debug.length; i++)
                    if (debug[i] != null && !debug[i].isEmpty())
                        writeParamDebugName(methodId, i, debug[i]);
        }

        SignatureTag sigTag = (SignatureTag) m.getTag(SignatureTag.NAME);
        if (sigTag != null) {
            try {
                writeMethodGenericSignature(methodId, sigTag.getSignature(), m.getParameterCount(),
                        name -> typeVariableId(name, m, methodId));
            } catch (RuntimeException ex) {
                System.err.println("WARNING: could not read the generic signature of " + methodId + ": " + ex.getMessage());
            }
        }
    }

    /** Annotations that are visible at runtime (what reflection, and so frameworks, see). */
    private static List<AnnotationTag> runtimeAnnotations(Host host) {
        List<AnnotationTag> result = new ArrayList<>();
        for (Tag t : host.getTags())
            if (t instanceof VisibilityAnnotationTag
                && ((VisibilityAnnotationTag) t).getVisibility() == AnnotationConstants.RUNTIME_VISIBLE
                && ((VisibilityAnnotationTag) t).getAnnotations() != null)
                result.addAll(((VisibilityAnnotationTag) t).getAnnotations());
        return result;
    }

    /** Receives one value of an annotation element. */
    private interface AnnotationValueSink {
        void accept(String element, int index, String valueKind, String value, String extra);
    }

    private void writeAnnotationValues(String kind, String annotated, AnnotationTag aTag) {
        String annotation = getAnnotationType(aTag);
        AnnotationValueSink sink = (el, index, valueKind, value, extra) ->
                writeAnnotationValue(kind, annotated, annotation, el, index, valueKind, value, extra);
        for (AnnotationElem e : aTag.getElems())
            writeAnnotationElemValues(e.getName(), e, annotated + "@" + annotation, sink);
    }

    /** Write the value of one element: each item of an array value, else the single value. */
    private void writeAnnotationElemValues(String element, AnnotationElem e, String nestedPrefix, AnnotationValueSink sink) {
        if (e instanceof AnnotationArrayElem) {
            int index = 0;
            for (AnnotationElem item : ((AnnotationArrayElem) e).getValues())
                writeOneAnnotationValue(element, index++, item, nestedPrefix, sink);
        } else
            writeOneAnnotationValue(element, -1, e, nestedPrefix, sink);
    }

    private void writeOneAnnotationValue(String element, int index, AnnotationElem e, String nestedPrefix, AnnotationValueSink sink) {
        if (e instanceof AnnotationStringElem)
            sink.accept(element, index, "string", ((AnnotationStringElem) e).getValue(), null);
        else if (e instanceof AnnotationBooleanElem)
            sink.accept(element, index, "boolean", String.valueOf(((AnnotationBooleanElem) e).getValue()), null);
        else if (e instanceof AnnotationIntElem) {
            int v = ((AnnotationIntElem) e).getValue();
            switch (e.getKind()) {
                case 'Z': sink.accept(element, index, "boolean", v != 0 ? "true" : "false", null); break;
                case 'B': sink.accept(element, index, "byte", str(v), null); break;
                case 'C': sink.accept(element, index, "char", String.valueOf((char) v), null); break;
                case 'S': sink.accept(element, index, "short", str(v), null); break;
                default:  sink.accept(element, index, "int", str(v), null);
            }
        } else if (e instanceof AnnotationLongElem)
            sink.accept(element, index, "long", String.valueOf(((AnnotationLongElem) e).getValue()), null);
        else if (e instanceof AnnotationFloatElem)
            sink.accept(element, index, "float", String.valueOf(((AnnotationFloatElem) e).getValue()), null);
        else if (e instanceof AnnotationDoubleElem)
            sink.accept(element, index, "double", String.valueOf(((AnnotationDoubleElem) e).getValue()), null);
        else if (e instanceof AnnotationEnumElem) {
            AnnotationEnumElem enumElem = (AnnotationEnumElem) e;
            sink.accept(element, index, "enum", enumElem.getConstantName(), TypeUtils.raiseTypeId(enumElem.getTypeName()));
        } else if (e instanceof AnnotationClassElem)
            sink.accept(element, index, "class", TypeUtils.raiseTypeId(((AnnotationClassElem) e).getDesc()), null);
        else if (e instanceof AnnotationAnnotationElem) {
            AnnotationTag inner = ((AnnotationAnnotationElem) e).getValue();
            String innerType = getAnnotationType(inner);
            String nestedId = nestedPrefix + "." + element + (index >= 0 ? "[" + index + "]" : "");
            sink.accept(element, index, "annotation", nestedId, innerType);
            AnnotationValueSink innerSink = (el, i, valueKind, value, extra) ->
                    writeAnnotationValue("annotation", nestedId, innerType, el, i, valueKind, value, extra);
            for (AnnotationElem innerElem : inner.getElems())
                writeAnnotationElemValues(innerElem.getName(), innerElem, nestedId, innerSink);
        } else
            System.err.println("WARNING: unknown annotation element, type: '" + e.getClass() + "', name: '" + e.getName() + "'");
    }

    // Type parameter names of classes and methods, by id (read from their signatures).
    private final Map<String, List<String>> typeParameterNamesCache = new ConcurrentHashMap<>();

    private List<String> typeParameterNamesOf(String id, Host host) {
        return typeParameterNamesCache.computeIfAbsent(id, k -> {
            SignatureTag tag = (SignatureTag) host.getTag(SignatureTag.NAME);
            if (tag == null)
                return Collections.emptyList();
            try {
                return typeParameterNames(tag.getSignature());
            } catch (RuntimeException ex) {
                return Collections.emptyList();
            }
        });
    }

    /**
     * The id of a type variable used in a signature: "owner::name", where the owner is the
     * method or class that declares it. The search follows Java's scoping: the method
     * itself, then its class, then the classes and methods enclosing it (a member class
     * that is not static sees its outer class's variables; a local or anonymous class sees
     * those of its enclosing method and class). "-::name" if no declaration is found.
     */
    private String typeVariableId(String name, SootMethod m, String methodId) {
        if (m != null && typeParameterNamesOf(methodId, m).contains(name))
            return methodId + "::" + name;
        SootClass c = m != null ? m.getDeclaringClass() : null;
        return typeVariableIdInClass(name, c);
    }

    private String typeVariableIdInClass(String name, SootClass c) {
        while (c != null) {
            String classId = c.getName();
            if (typeParameterNamesOf(classId, c).contains(name))
                return classId + "::" + name;
            // A local or anonymous class: its enclosing method first.
            EnclosingMethodTag enclosing = (EnclosingMethodTag) c.getTag(EnclosingMethodTag.NAME);
            if (enclosing != null && enclosing.getEnclosingMethod() != null && c.hasOuterClass()) {
                SootClass outer = c.getOuterClassUnsafe();
                for (SootMethod om : outer.getMethods())
                    if (om.getName().equals(enclosing.getEnclosingMethod())
                        && ASMBackendUtils.toTypeDesc(om.makeRef()).equals(enclosing.getEnclosingMethodSig())) {
                        String omId = methodSig(om, null);
                        if (typeParameterNamesOf(omId, om).contains(name))
                            return omId + "::" + name;
                    }
            }
            c = enclosingClassForTypeVariables(c);
        }
        return "-::" + name;
    }

    /** The class whose type variables a class can use, or null. */
    private static SootClass enclosingClassForTypeVariables(SootClass c) {
        String internalName = c.getName().replace('.', '/');
        for (Tag t : c.getTags())
            if (t instanceof InnerClassTag) {
                InnerClassTag ict = (InnerClassTag) t;
                if (internalName.equals(ict.getInnerClass())) {
                    if ((ict.getAccessFlags() & 0x0008) != 0)     // static member class
                        return null;
                    if (ict.getOuterClass() != null)
                        return Scene.v().getSootClassUnsafe(ict.getOuterClass().replace('/', '.'));
                }
            }
        // Local and anonymous classes (EnclosingMethod attribute).
        return c.hasOuterClass() ? c.getOuterClassUnsafe() : null;
    }

    void writeAndroidEntryPoint(SootMethod m) {
        _db.add(ANDROID_ENTRY_POINT, _rep.signature(m));
    }

    void writeClassOrInterfaceType(SootClass c) {
        String classStr = c.getName();
        if (c.isPhantom()) {
            phantoms.reportPhantom("Interface", classStr);
            writePhantomType(c);
        }
        _db.add(c.isInterface() ? INTERFACE_TYPE : CLASS_TYPE, classStr);
        writeClassHeap(Representation.classConstant(c), classStr);
        if (c.getTag("VisibilityAnnotationTag") != null) {
            VisibilityAnnotationTag vTag = (VisibilityAnnotationTag) c.getTag("VisibilityAnnotationTag");
            for (AnnotationTag aTag : vTag.getAnnotations()) {
                _db.add(TYPE_ANNOTATION, classStr, getAnnotationType(aTag));
                writeAnnotationElements("type", classStr, null, aTag.getElems());
                writeAnnotationValues("type", classStr, getAnnotationType(aTag), aTag.getElems());
            }
        }
        for (AnnotationTag aTag : runtimeAnnotations(c))
            writeAnnotationValues("type", classStr, aTag);
        SignatureTag sigTag = (SignatureTag) c.getTag(SignatureTag.NAME);
        if (sigTag != null) {
            try {
                writeClassGenericSignature(classStr, sigTag.getSignature(), name -> typeVariableIdInClass(name, c));
            } catch (RuntimeException ex) {
                System.err.println("WARNING: could not read the generic signature of " + classStr + ": " + ex.getMessage());
            }
        }
        _db.add(TYPE_SIMPLENAME, classStr, c.getShortName());
    }

    /**
     * Write an annotation element. Annotation elements may be nested, so we
     * have to generate facts that describe their structure as well.
     *
     * @param targetType  the type of the language construct that is annotated (e.g., "method")
     * @param target      the language construct that is annotated
     * @param parentId    the ID of the parent of the annotation (or "0" for root)
     * @param thisId      the annotation ID (e.g., an index to distinguish from siblings)
     * @param ae          the annotation element
     */
    private void writeAnnotationElement(String targetType, String target, String parentId, String thisId, AnnotationElem ae) {
        if (ae instanceof AnnotationArrayElem) {
            writeAnnotationElements(targetType, target, thisId, ((AnnotationArrayElem)ae).getValues());
        } else if (ae instanceof AnnotationEnumElem) {
            AnnotationEnumElem enumElem = (AnnotationEnumElem)ae;
            writeAnnotationElement(targetType, target, parentId, thisId, enumElem.getName(), TypeUtils.raiseTypeId(enumElem.getTypeName()), enumElem.getConstantName());
        } else if (ae instanceof AnnotationStringElem) {
            AnnotationStringElem ase = (AnnotationStringElem)ae;
            writeAnnotationElement(targetType, target, parentId, thisId, ase.getName(), ase.getValue(), "-");
        } else if (ae instanceof AnnotationBooleanElem) {
            AnnotationBooleanElem abe = (AnnotationBooleanElem)ae;
            writeAnnotationElement(targetType, target, parentId, thisId, abe.getName(), String.valueOf(abe.getValue()), "-");
        } else if (ae instanceof AnnotationFloatElem) {
            AnnotationFloatElem afe = (AnnotationFloatElem)ae;
            writeAnnotationElement(targetType, target, parentId, thisId, afe.getName(), String.valueOf(afe.getValue()), "-");
        } else if (ae instanceof AnnotationLongElem) {
            AnnotationLongElem ale = (AnnotationLongElem)ae;
            writeAnnotationElement(targetType, target, parentId, thisId, ale.getName(), String.valueOf(ale.getValue()), "-");
        } else if (ae instanceof AnnotationDoubleElem) {
            AnnotationDoubleElem ade = (AnnotationDoubleElem)ae;
            writeAnnotationElement(targetType, target, parentId, thisId, ade.getName(), String.valueOf(ade.getValue()), "-");
        } else if (ae instanceof AnnotationIntElem) {
            AnnotationIntElem aie = (AnnotationIntElem)ae;
            writeAnnotationElement(targetType, target, parentId, thisId, aie.getName(), str(aie.getValue()), "-");
        } else if (ae instanceof AnnotationClassElem) {
            AnnotationClassElem ace = (AnnotationClassElem)ae;
            writeAnnotationElement(targetType, target, parentId, thisId, ace.getName(), TypeUtils.raiseTypeId(ace.getDesc()), "-");
        } else if (ae instanceof AnnotationAnnotationElem) {
            AnnotationAnnotationElem aae = (AnnotationAnnotationElem)ae;
            // Write a dummy annotation node, followed by its contents.
            writeAnnotationElement(targetType, target, parentId, thisId, "INNER-ANNOTATION", "-", null);
            writeAnnotationElements(targetType, target, thisId, aae.getValue().getElems());
        } else
            System.err.println("WARNING: unknown annotation element, type: '" + ae.getClass() + "', name: '" + ae.getName() + "'");
    }

    // Helper method used by writeAnnotationElement().
    private void writeAnnotationElements(String targetType, String target, String parentId,
                                         Iterable<AnnotationElem> elements) {
        if (parentId == null)
            parentId = "0";
        int id = 0;
        for (AnnotationElem ae : elements)
            writeAnnotationElement(targetType, target, parentId, parentId + "." + (id++), ae);
    }

    /**
     * Write the values of an annotation's elements as AnnotationValue facts: one
     * per scalar element (index 0) and one per item of an array element (index
     * 0, 1, ...), each with the annotation type and the element name, so a rule
     * can ask for exactly @A(x = ...) on a target. The value's type column is
     * java.lang.String, java.lang.Class, a primitive type, the enum type (the value
     * is the constant's name) or the annotation type of a nested annotation. A
     * nested annotation's value is an id, "target@Annotation.element[index]", under
     * which its own elements are written with kind "annotation".
     *
     * @param kind        the kind of the annotated construct ("type", "method", "field", "param", "annotation")
     * @param target      the annotated construct
     * @param annotation  the annotation type
     * @param elements    the annotation's elements
     */
    private void writeAnnotationValues(String kind, String target, String annotation, Iterable<AnnotationElem> elements) {
        for (AnnotationElem ae : elements) {
            String element = ae.getName();
            if (ae instanceof AnnotationArrayElem) {
                int index = 0;
                for (AnnotationElem item : ((AnnotationArrayElem) ae).getValues())
                    writeAnnotationValue(kind, target, annotation, element, index++, item);
            } else
                writeAnnotationValue(kind, target, annotation, element, 0, ae);
        }
    }

    private void writeAnnotationValue(String kind, String target, String annotation, String element, int index, AnnotationElem ae) {
        String value, type;
        if (ae instanceof AnnotationStringElem) {
            value = ((AnnotationStringElem) ae).getValue();
            type = "java.lang.String";
        } else if (ae instanceof AnnotationClassElem) {
            value = TypeUtils.raiseTypeId(((AnnotationClassElem) ae).getDesc());
            type = "java.lang.Class";
        } else if (ae instanceof AnnotationEnumElem) {
            AnnotationEnumElem enumElem = (AnnotationEnumElem) ae;
            value = enumElem.getConstantName();
            type = TypeUtils.raiseTypeId(enumElem.getTypeName());
        } else if (ae instanceof AnnotationBooleanElem) {
            value = String.valueOf(((AnnotationBooleanElem) ae).getValue());
            type = "boolean";
        } else if (ae instanceof AnnotationIntElem) {
            AnnotationIntElem aie = (AnnotationIntElem) ae;
            switch (aie.getKind()) {
                case 'Z': value = String.valueOf(aie.getValue() != 0); type = "boolean"; break;
                case 'C': value = String.valueOf((char) aie.getValue()); type = "char"; break;
                case 'B': value = str(aie.getValue()); type = "byte"; break;
                case 'S': value = str(aie.getValue()); type = "short"; break;
                default:  value = str(aie.getValue()); type = "int";
            }
        } else if (ae instanceof AnnotationLongElem) {
            value = String.valueOf(((AnnotationLongElem) ae).getValue());
            type = "long";
        } else if (ae instanceof AnnotationFloatElem) {
            value = String.valueOf(((AnnotationFloatElem) ae).getValue());
            type = "float";
        } else if (ae instanceof AnnotationDoubleElem) {
            value = String.valueOf(((AnnotationDoubleElem) ae).getValue());
            type = "double";
        } else if (ae instanceof AnnotationAnnotationElem) {
            AnnotationTag nested = ((AnnotationAnnotationElem) ae).getValue();
            type = getAnnotationType(nested);
            value = target + "@" + annotation + "." + element + "[" + index + "]";
            writeAnnotationValues("annotation", value, type, nested.getElems());
        } else {
            System.err.println("WARNING: unknown annotation element, type: '" + ae.getClass() + "', name: '" + element + "'");
            return;
        }
        _db.add(JACKEE_ANNOTATION_VALUE, kind, target, annotation, element, str(index), value, type);
    }

    void writeDirectSuperclass(SootClass sub, SootClass sup) {
        _db.add(DIRECT_SUPER_CLASS, writeType(sub), writeType(sup));
    }

    void writeDirectSuperinterface(SootClass clazz, SootClass iface) {
        _db.add(DIRECT_SUPER_IFACE, writeType(clazz), writeType(iface));
    }

    private String writeType(SootClass c) {
        // The type itself is already taken care of by writing the
        // SootClass declaration, so we don't actually write the type
        // here, and just return the string.
        return c.getName();
    }

    private String writeType(Type t) {
        String result = t.toString();

        if (t instanceof ArrayType) {
            Type componentType = ((ArrayType) t).getElementType();
            writeArrayTypes(result, writeType(componentType));
        }
        else if (t instanceof PrimType || t instanceof NullType ||
                t instanceof RefType || t instanceof VoidType || t instanceof BottomType) {
            // taken care of by the standard facts
        }
        else
            throw new RuntimeException("Don't know what to do with type " + t);

        return result;
    }

    void writePhantomType(Type t) {
        phantoms.reportPhantom("Type", t.toString());
        writePhantomType(writeType(t));
    }

    private void writePhantomType(SootClass c) {
        writePhantomType(writeType(c));
    }

    protected void writePhantomMethod(String sig) {
        phantoms.reportPhantom("Method", sig);
        super.writePhantomMethod(sig);
    }

    void writePhantomBasedMethod(String sig) {
        phantoms.reportPhantomSignature(sig);
        _db.add(PHANTOM_BASED_METHOD, sig);
    }

    void writeEnterMonitor(InstrInfo ii, Local var) {
        String methodId = ii.methodId;
        _db.add(ENTER_MONITOR, ii.insn, str(ii.index), _rep.local(methodId, var), methodId);
    }

    void writeExitMonitor(InstrInfo ii, Local var) {
        String methodId = ii.methodId;
        _db.add(EXIT_MONITOR, ii.insn, str(ii.index), _rep.local(methodId, var), methodId);
    }

    void writeAssignLocal(InstrInfo ii, Local to, Local from) {
        String methodId = ii.methodId;
        writeAssignLocal(ii.insn, ii.index, _rep.local(methodId, from), _rep.local(ii.methodId, to), methodId);
    }

    void writeAssignThisToLocal(InstrInfo ii, Local to) {
        String methodId = ii.methodId;
        writeAssignLocal(ii.insn, ii.index, _rep.thisVar(methodId), _rep.local(methodId, to), methodId);
    }

    void writeAssignLocal(InstrInfo ii, Local to, ParameterRef ref) {
        String methodId = ii.methodId;
        writeAssignLocal(ii.insn, ii.index, _rep.param(methodId, ref.getIndex()), _rep.local(methodId, to), methodId);
    }

    void writePhiAssign(String methodId, AssignStmt stmt, Local left, PhiExpr phiExpr, SessionCounter session) {
        Collection<InstrInfo> newAssignments = new ArrayList<>();
        for (Value alternative : (phiExpr).getValues()) {
            InstrInfo altInstrInfo = new InstrInfo(methodId, "phi-assign", session);
            writeAssignLocal(altInstrInfo, left, (Local) alternative);
            newAssignments.add(altInstrInfo);
        }
        expandedPhiNodes.put(stmt, newAssignments);
    }

    void writeWithPossiblePhiTarget(Unit target, SessionCounter session,
                                            Consumer<Integer> writerLambda) {
        Collection<InstrInfo> phiNodes = expandedPhiNodes.get(target);
        if (phiNodes == null) {
            session.calcInstructionIndex(target);
            int indexTo = session.getInstructionIndex(target);
            writerLambda.accept(indexTo);
        } else {
            Collection<Integer> targetIndices = phiNodes.stream().map(ii -> ii.index).collect(Collectors.toList());
            for (int indexTo : targetIndices)
                writerLambda.accept(indexTo);
        }
    }

    void writeAssignInvoke(SootMethod inMethod, Stmt stmt, InstrInfo ii, Local to, SessionCounter session) {
        String invokeInstructionId = writeInvoke(inMethod, stmt, ii, session);
        _db.add(ASSIGN_RETURN_VALUE, invokeInstructionId, _rep.local(ii.methodId, to));
    }

    private void writeArraySize(InstrInfo ii, Value sizeVal, int pos, String heap) {
        if (sizeVal instanceof IntConstant) {
            IntConstant size = (IntConstant) sizeVal;
            _db.add(ARRAY_ALLOC_CONST_SIZE, ii.insn, str(pos), str(size.value));
            if(size.value == 0) _db.add(EMPTY_ARRAY, heap);
        }
        else if (sizeVal instanceof Local)
            _db.add(ARRAY_ALLOC, ii.insn, str(pos), _rep.local(ii.methodId, (Local)sizeVal));
    }

    void writeAssignHeapAllocation(Stmt stmt, InstrInfo ii, Local l, Value expr, SessionCounter session) {
        String methodId = ii.methodId;
        String heap = _rep.heapAlloc(methodId, expr, session);

        _db.add(NORMAL_HEAP, heap, writeType(expr.getType()));
        _db.add(ASSIGN_HEAP_ALLOC, ii.insn, str(ii.index), heap, _rep.local(methodId, l), methodId, ""+getLineNumberFromStmt(stmt));

        if (expr instanceof NewArrayExpr) {
            NewArrayExpr newArray = (NewArrayExpr) expr;
            writeArraySize(ii, newArray.getSize(), 0, heap);
        }
    }

    private static int getLineNumberFromStmt(Stmt stmt) {
        LineNumberTag tag = (LineNumberTag) stmt.getTag("LineNumberTag");
        return tag == null ? 0 : tag.getLineNumber();
    }

    private Type getComponentType(ArrayType type) {
        // Soot calls the component type of an array type the "element
        // type", which is rather confusing, since in an array type
        // A[][][], the JVM Spec defines A to be the element type, and
        // A[][] is the component type.
        return type.getElementType();
    }

    /**
     * NewMultiArray is slightly complicated because an array needs to
     * be allocated separately for every dimension of the array.
     */
    void writeAssignNewMultiArrayExpr(Stmt stmt, InstrInfo ii, Local l, NewMultiArrayExpr expr, SessionCounter session) {
        writeAssignNewMultiArrayExprHelper(stmt, ii, l, _rep.local(ii.methodId, l), expr, (ArrayType) expr.getType(), session, 0);
    }

    private void writeAssignNewMultiArrayExprHelper(Stmt stmt, InstrInfo ii, Local l, String assignTo, NewMultiArrayExpr expr, ArrayType arrayType, SessionCounter session, int pos) {
        String methodId = ii.methodId;
        String heap = _rep.heapMultiArrayAlloc(methodId, /* expr, */ arrayType, session);

        _db.add(NORMAL_HEAP, heap, writeType(arrayType));
        _db.add(ASSIGN_HEAP_ALLOC, ii.insn, str(ii.index), heap, assignTo, methodId, ""+getLineNumberFromStmt(stmt));
        if (pos < expr.getSizeCount())
            writeArraySize(ii, expr.getSize(pos), pos, heap);

        Type componentType = getComponentType(arrayType);
        if (componentType instanceof ArrayType) {
            String childAssignTo = _rep.newLocalIntermediate(methodId, l, session);
            writeAssignNewMultiArrayExprHelper(stmt, new InstrInfo(ii.methodId, "assign-new-multi-array", session), l, childAssignTo, expr, (ArrayType) componentType, session, pos+1);

            String storeInsn = ii.insn;
            _db.add(STORE_ARRAY_INDEX, storeInsn, str(ii.index), childAssignTo, assignTo, methodId);
            writeLocal(childAssignTo, writeType(componentType), methodId);
            _db.add(ARRAY_INSN_INDEX, storeInsn, childAssignTo);
        }
    }

    // The commented-out code below is what used to be in Doop2. It is not
    // equivalent to code in old Doop. I (YS) tried to have a more compatible
    // approach for comparison purposes.
    /*
    public void writeAssignNewMultiArrayExpr(SootMethod m, Stmt stmt, Local l, NewMultiArrayExpr expr, SessionCounter session) {
        // what is a normal object?
        String heap = _rep.heapAlloc(m, expr, session);

        _db.addInput("NormalObject",
                _db.asEntity(heap),
                writeType(expr.getType()));

        // local variable to assign the current array allocation to.
        String assignTo = _rep.local(m, l);

        Type type = (ArrayType) expr.getType();
        int dimensions = 0;
        while(type instanceof ArrayType)
            {
                ArrayType arrayType = (ArrayType) type;

                // make sure we store the type
                writeType(type);

                type = getComponentType(arrayType);
                dimensions++;
            }

        Type elementType = type;

        int index = session.calcInstructionIndex(stmt);
        String rep = _rep.instruction(m, stmt, index);

        _db.addInput("AssignMultiArrayAllocation",
                _db.asEntity(rep),
                _db.asIntColumn(str(index)),
                _db.asEntity(heap),
                _db.asIntColumn(str(dimensions)),
                _db.asEntity(assignTo),
                _db.asEntity("Method", _rep.method(m)));

    // idea: do generate the heap allocations, but not the assignments
    // (to array indices). Do store the type of those heap allocations
    }
    */

    void writeAssignStringConstant(Stmt stmt, InstrInfo ii, Local l, StringConstant s) {
        String constant = s.toString();
        String content = constant.substring(1, constant.length() - 1);
        String heapId = writeStringConstant(content);
        String methodId = ii.methodId;
        _db.add(ASSIGN_HEAP_ALLOC, ii.insn, str(ii.index), heapId, _rep.local(methodId, l), methodId, ""+getLineNumberFromStmt(stmt));
    }

    void writeAssignNull(InstrInfo ii, Local l) {
        String methodId = ii.methodId;
        _db.add(ASSIGN_NULL, ii.insn, str(ii.index), _rep.local(methodId, l), methodId);
    }

    void writeAssignNumConstant(InstrInfo ii, Local l, NumericConstant constant) {
        String methodId = ii.methodId;
        _db.add(ASSIGN_NUM_CONST, ii.insn, str(ii.index), constant.toString(), _rep.local(methodId, l), methodId);
    }

    private void writeAssignMethodHandleConstant(InstrInfo ii, Local l, MethodHandle constant) {
        String handleMethod = Representation.signature(constant.getMethodRef());
        String heap = methodHandleConstant(handleMethod);

        if (constant.getMethodRef() != null) {
            SigInfo si = new SigInfo(constant.getMethodRef(), false);

            writeMethodHandleConstant(heap, handleMethod, si.retType, si.paramTypes, si.arity);
            String methodId = ii.methodId;
            _db.add(ASSIGN_HEAP_ALLOC, ii.insn, str(ii.index), heap, _rep.local(methodId, l), methodId, "0");
        }
    }

    private void writeAssignMethodTypeConstant(InstrInfo ii, Local l, DoopAddons.MethodType constant) {
        String retType = constant.getReturnType();
        List<String> paramTypesList = constant.getParameterTypes();
        int arity = paramTypesList.size();
        String[] paramTypes = new String[arity];
        paramTypes = paramTypesList.toArray(paramTypes);
        writeMethodTypeConstant(retType, paramTypes, null);
        String params = concatenate(paramTypes);
        String mt = "<method type (" + params + ")" + retType + ">";
        String methodId = ii.methodId;
        _db.add(ASSIGN_HEAP_ALLOC, ii.insn, str(ii.index), mt, _rep.local(methodId, l), methodId, "0");
    }

    void writeAssignClassConstant(InstrInfo ii, Local l, ClassConstant constant) {
        writeAssignClassConstant(ii, l, new ClassConstantInfo(constant));
    }

    private void writeAssignClassConstant(InstrInfo ii, Local l, ClassConstantInfo info) {
        if (info.isMethodType)
            writeMethodTypeConstant(info.heap);
        else
            writeClassHeap(info.heap, info.actualType);

        // REVIEW: the class object is not explicitly written. Is this always ok?
        String methodId = ii.methodId;
        _db.add(ASSIGN_HEAP_ALLOC, ii.insn, str(ii.index), info.heap, _rep.local(methodId, l), methodId, "0");
    }

    void writeAssignCast(InstrInfo ii, Local to, Local from, Type t) {
        String methodId = ii.methodId;
        _db.add(ASSIGN_CAST, ii.insn, str(ii.index), _rep.local(methodId, from), _rep.local(methodId, to), writeType(t), methodId);
    }

    void writeAssignCastNumericConstant(InstrInfo ii, Local to, NumericConstant constant, Type t) {
        String methodId = ii.methodId;
        String val = constant.toString();
        if (constant instanceof ArithmeticConstant) {
            if (constant instanceof LongConstant)
                writeNumConstantRaw(val, "long");
            else if (constant instanceof IntConstant)
                writeNumConstantRaw(val, "int");
            else
                System.err.println("WARNING: arithmetic constant is not long/int: " + constant);
        }
        _db.add(ASSIGN_CAST_NUM_CONST, ii.insn, str(ii.index), val, _rep.local(methodId, to), writeType(t), methodId);
    }

    void writeAssignCastNull(InstrInfo ii, Local to, Type t) {
        String methodId = ii.methodId;
        _db.add(ASSIGN_CAST_NULL, ii.insn, str(ii.index), _rep.local(methodId, to), writeType(t), methodId);
    }

    void writeStoreInstanceField(InstrInfo ii, SootField f, Local base, Local from) {
        writeInstanceField(ii, f, base, from, STORE_INST_FIELD);
    }

    void writeLoadInstanceField(InstrInfo ii, SootField f, Local base, Local to) {
        writeInstanceField(ii, f, base, to, LOAD_INST_FIELD);
    }

    private void writeInstanceField(InstrInfo ii, SootField f, Local base, Local var, PredicateFile storeOrLoadInstField) {
        String methodId = ii.methodId;
        String fieldId = writeField(f);
        if (fieldId != null)
            _db.add(storeOrLoadInstField, ii.insn, str(ii.index), _rep.local(methodId, var), _rep.local(methodId, base), fieldId, methodId);
    }

    void writeStoreStaticField(InstrInfo ii, SootField f, Local from) {
        writeStaticField(ii, f, from, STORE_STATIC_FIELD);
    }

    void writeLoadStaticField(InstrInfo ii, SootField f, Local to) {
        writeStaticField(ii, f, to, LOAD_STATIC_FIELD);
    }

    private void writeStaticField(InstrInfo ii, SootField f, Local var, PredicateFile staticFieldFacts) {
        String methodId = ii.methodId;
        String fieldId = writeField(f);
        if (fieldId != null)
            _db.add(staticFieldFacts, ii.insn, str(ii.index), _rep.local(methodId, var), fieldId, methodId);
    }

    void writeLoadArrayIndex(Stmt stmt, InstrInfo ii, Local base, Local to, Value arrIndex) {
        writeLoadOrStoreArrayIndex(stmt, ii, base, to, arrIndex, LOAD_ARRAY_INDEX);
    }

    void writeStoreArrayIndex(Stmt stmt, InstrInfo ii, Local base, Local from, Value arrIndex) {
        writeLoadOrStoreArrayIndex(stmt, ii, base, from, arrIndex, STORE_ARRAY_INDEX);
    }

    private void writeLoadOrStoreArrayIndex(Stmt stmt, InstrInfo ii, Local base, Local var, Value arrIndex, PredicateFile predicateFile) {
        String methodId = ii.methodId;
        String insn = ii.insn;
        _db.add(predicateFile, insn, str(ii.index), _rep.local(methodId, var), _rep.local(methodId, base), methodId);

        if (arrIndex instanceof Local)
            _db.add(ARRAY_INSN_INDEX, insn, _rep.local(methodId, (Local) arrIndex));
        else if (arrIndex instanceof IntConstant)
            _db.add(ARRAY_NUM_INDEX, insn, str(((IntConstant) arrIndex).value));
        else
            throw new RuntimeException("Cannot handle assignment: " + stmt + " (index: " + arrIndex.getClass() + ")");
    }

    private void writeApplicationClass(SootClass application) {
        _db.add(APP_CLASS, writeType(application));
    }

    String writeField(SootField f) {
        if (f == null) {
            System.err.println("WARNING: null field encountered.");
            return null;
        }
        String fieldId = _rep.signature(f);
        _db.add(FIELD_SIGNATURE, fieldId, writeType(f.getDeclaringClass()), Representation.simpleName(f), writeType(f.getType()));
        if (f.getTag("VisibilityAnnotationTag") != null) {
            VisibilityAnnotationTag vTag = (VisibilityAnnotationTag) f.getTag("VisibilityAnnotationTag");
            for (AnnotationTag aTag : vTag.getAnnotations()) {
                _db.add(FIELD_ANNOTATION, fieldId, getAnnotationType(aTag));
                writeAnnotationElements("field", fieldId, null, aTag.getElems());
                writeAnnotationValues("field", fieldId, getAnnotationType(aTag), aTag.getElems());
            }
        }
        // writeField() also runs for every field access; write these once per field.
        if (!fieldExtrasWritten.add(fieldId))
            return fieldId;
        for (AnnotationTag aTag : runtimeAnnotations(f))
            writeAnnotationValues("field", fieldId, aTag);
        SignatureTag sigTag = (SignatureTag) f.getTag(SignatureTag.NAME);
        if (sigTag != null) {
            try {
                writeFieldGenericSignature(fieldId, sigTag.getSignature(), name -> typeVariableIdInClass(name, f.getDeclaringClass()));
            } catch (RuntimeException ex) {
                System.err.println("WARNING: could not read the generic signature of " + fieldId + ": " + ex.getMessage());
            }
        }
        return fieldId;
    }

    void writeFieldModifier(SootField f, String modifier) {
        String fieldId = _rep.signature(f);
        _db.add(FIELD_MODIFIER, modifier, fieldId);
    }

    void writeClassModifier(SootClass c, String modifier) {
        writeClassModifier(c.getName(), modifier);
    }

    void writeMethodModifier(String methodId, String modifier) {
        _db.add(METHOD_MODIFIER, modifier, methodId);
    }

    void writeReturn(InstrInfo ii, Local l) {
        String methodId = ii.methodId;
        _db.add(RETURN, ii.insn, str(ii.index), _rep.local(methodId, l), methodId);
    }

    void writeReturnVoid(InstrInfo ii) {
        _db.add(RETURN_VOID, ii.insn, str(ii.index), ii.methodId);
    }

    // The return var of native methods is exceptional, in that it does not
    // correspond to a return instruction.
    void writeNativeReturnVar(String methodId, Type returnType) {
        if (!(returnType instanceof VoidType)) {
            String var = _rep.nativeReturnVar(methodId);
            _db.add(NATIVE_RETURN_VAR, var, methodId);
            writeLocal(var, writeType(returnType), methodId);
        }
    }

    void writeGoto(GotoStmt stmt, InstrInfo ii, SessionCounter session) {
        session.calcInstructionIndex(stmt);
        writeWithPossiblePhiTarget(stmt.getTarget(), session, (indexTo -> _db.add(GOTO, ii.insn, str(ii.index), str(indexTo), ii.methodId)));
    }

    /**
     * If
     */
    void writeIf(IfStmt stmt, InstrInfo ii, int indexTo) {
        // index was already computed earlier
        int index = ii.index;
        String insn = ii.insn;

        String methodId = ii.methodId;
        writeIf(insn, index, indexTo, methodId);

        Value condStmt = stmt.getCondition();
        if (condStmt instanceof ConditionExpr) {
            ConditionExpr condition = (ConditionExpr) condStmt;

            Local dummy = new JimpleLocal("tmp" + insn, BooleanType.v());
            writeDummyIfVar(insn, _rep.local(methodId, dummy));

            if (condition instanceof EqExpr)
                writeOperatorAt(insn, "==");
            else if (condition instanceof NeExpr)
                writeOperatorAt(insn, "!=");
            else if (condition instanceof GeExpr)
                writeOperatorAt(insn, ">=");
            else if (condition instanceof GtExpr)
                writeOperatorAt(insn, ">");
            else if (condition instanceof LeExpr)
                writeOperatorAt(insn, "<=");
            else if (condition instanceof LtExpr)
                writeOperatorAt(insn, "<");

            if (condition.getOp1() instanceof Local) {
                Local op1 = (Local) condition.getOp1();
                writeIfVar(insn, L_OP, _rep.local(methodId, op1));
            } else if (condition.getOp1() instanceof NumericConstant) {
                NumericConstant op1 = (NumericConstant) condition.getOp1();
                writeIfConstant(insn, L_OP, op1.toString());
            }

            if (condition.getOp2() instanceof Local) {
                Local op2 = (Local) condition.getOp2();
                writeIfVar(insn, R_OP, _rep.local(methodId, op2));
            } else if (condition.getOp2() instanceof NumericConstant) {
                NumericConstant op2 = (NumericConstant)condition.getOp2();
                writeIfConstant(insn, R_OP, op2.toString());
            }
        }
    }

    void writeTableSwitch(TableSwitchStmt stmt, InstrInfo ii, SessionCounter session) {
        String methodId = ii.methodId;
        Value v = writeImmediate(stmt, methodId, stmt.getKey(), null, session);
        if(!(v instanceof Local))
            throw new RuntimeException("Unexpected key for TableSwitch statement " + v + " " + v.getClass());

        Local l = (Local) v;
        String insn = ii.insn;
        _db.add(TABLE_SWITCH, insn, str(ii.index), _rep.local(methodId, l), methodId);

        writeTableSwitchTarget(stmt, session, insn);

        session.calcInstructionIndex(stmt.getDefaultTarget());
        int defaultIndex = session.getInstructionIndex(stmt.getDefaultTarget());
        _db.add(TABLE_SWITCH_DEFAULT, insn, str(defaultIndex));
    }

    private void writeTableSwitchTarget(TableSwitchStmt stmt, SessionCounter session, String insn) {
        for (int tgIndex = stmt.getLowIndex(), i = 0; tgIndex <= stmt.getHighIndex(); tgIndex++, i++) {
            String tgIndexStr = str(tgIndex);
            writeWithPossiblePhiTarget(stmt.getTarget(i), session, (indexTo -> _db.add(TABLE_SWITCH_TARGET, insn, tgIndexStr, str(indexTo))));
        }
    }

    void writeLookupSwitch(LookupSwitchStmt stmt, InstrInfo ii, SessionCounter session) {
        String methodId = ii.methodId;
        int stmtIndex = session.getInstructionIndex(stmt);

        Value v = writeImmediate(stmt, methodId, stmt.getKey(), null, session);

        if(!(v instanceof Local))
            throw new RuntimeException("Unexpected key for TableSwitch statement " + v + " " + v.getClass());

        Local l = (Local) v;
        String insn = ii.insn;

        _db.add(LOOKUP_SWITCH, insn, str(stmtIndex), _rep.local(methodId, l), methodId);

        writeLookupSwitchTarget(stmt, session, insn);

        session.calcInstructionIndex(stmt.getDefaultTarget());
        int defaultIndex = session.getInstructionIndex(stmt.getDefaultTarget());

        _db.add(LOOKUP_SWITCH_DEFAULT, insn, str(defaultIndex));
    }

    private void writeLookupSwitchTarget(LookupSwitchStmt stmt, SessionCounter session, String insn) {
        for (int i = 0, end = stmt.getTargetCount(); i < end; i++) {
            int tgIndex = stmt.getLookupValue(i);
            writeWithPossiblePhiTarget(stmt.getTarget(i), session, (indexTo -> _db.add(LOOKUP_SWITCH_TARGET, insn, str(tgIndex), str(indexTo))));
        }
    }

    void writeUnsupported(Unit unit, InstrInfo ii, SessionCounter session) {
        int index = session.calcInstructionIndex(unit);
        _db.add(UNSUPPORTED_INSTRUCTION, ii.insn, str(index), ii.methodId);
    }

    /**
     * Throw statement
     */
    void writeThrow(String methodId, Unit unit, Local l, SessionCounter session) {
        int index = session.calcInstructionIndex(unit);
        String insn = _rep.throwLocal(methodId, l, session);
        _db.add(THROW, insn, str(index), _rep.local(methodId, l), methodId);
    }

    /**
     * Throw null
     */
    void writeThrowNull(InstrInfo ii) {
        _db.add(THROW_NULL, ii.insn, str(ii.index), ii.methodId);
    }

    void writeExceptionHandlerPrevious(String methodId, Trap current, Trap previous, SessionCounter counter) {
        writeExceptionHandlerPrevious(_rep.handler(methodId, current, counter), _rep.handler(methodId, previous, counter));
    }

    void writeExceptionHandler(String methodId, Trap handler, SessionCounter session) {
        SootClass exc = handler.getException();

        Local caught;
        {
            Unit handlerUnit = handler.getHandlerUnit();
            IdentityStmt stmt = (IdentityStmt) handlerUnit;
            Value left = stmt.getLeftOp();
            Value right = stmt.getRightOp();

            if (right instanceof CaughtExceptionRef && left instanceof Local) {
                caught = (Local) left;
            }
            else {
                throw new RuntimeException("Unexpected start of exception handler: " + handlerUnit);
            }
        }

        String insn = _rep.handler(methodId, handler, session);
        int handlerIndex = session.getInstructionIndex(handler.getHandlerUnit());
        session.calcInstructionIndex(handler.getBeginUnit());
        int beginIndex = session.getInstructionIndex(handler.getBeginUnit());
        session.calcInstructionIndex(handler.getEndUnit());
        int endIndex = session.getInstructionIndex(handler.getEndUnit());
        writeExceptionHandler(insn, methodId, handlerIndex, exc.getName(), beginIndex, endIndex);
        writeExceptionHandlerFormal(insn, _rep.local(methodId, caught));
    }

    void writeThisVar(String methodId, SootClass declaringClass) {
        String thisVar = _rep.thisVar(methodId);
        String type = writeType(declaringClass);
        writeThisVar(methodId, thisVar, type);
    }

    void writeMethodDeclaresException(SootMethod m, SootClass exception) {
        writeMethodDeclaresException(methodSig(m, null), writeType(exception));
    }

    void writeFormalParam(String methodId, Type type, int i) {
        String var = _rep.param(methodId, i);
        writeFormalParam(methodId, var, writeType(type), i);
    }

    void writeLocal(String methodId, Local l) {
        String local = _rep.local(methodId, l);
        Type type;

        if (_varTypeMap.containsKey(local))
            type = _varTypeMap.get(local);
        else {
            type = l.getType();
            _varTypeMap.put(local, type);
        }

        writeLocal(local, writeType(type), methodId);
        _db.add(VAR_SIMPLENAME, local, l.getName());
    }

    private Local freshLocal(String inMethod, String basename, Type type, SessionCounter session) {
        String varname = basename + session.nextNumber(basename);
        Local l = new JimpleLocal(varname, type);
        writeLocal(inMethod, l);
        return l;
    }

    private FreshAssignLocal newAssignForFreshLocal(String inMethod, String basename, Type type, SessionCounter session) {
        return newInstructionWithFreshLocal(inMethod, "fresh-null-assign", basename, type, session);
    }

    private FreshAssignLocal newInstructionWithFreshLocal(String inMethod, String kind, String basename, Type type, SessionCounter session) {
        return new FreshAssignLocal(freshLocal(inMethod, basename, type, session),
                new InstrInfo(inMethod, kind, session));
    }

    static class FreshAssignLocal {
        final Local local;
        final InstrInfo ii;

        FreshAssignLocal(Local local, InstrInfo ii) {
            this.local = local;
            this.ii = ii;
        }
    }

    Local writeStringConstantExpression(Stmt stmt, String methodId, StringConstant constant, SessionCounter session) {
        // introduce a new temporary variable
        FreshAssignLocal fal = newAssignForFreshLocal(methodId, "$stringconstant", RefType.v("java.lang.String"), session);
        Local l = fal.local;
        writeAssignStringConstant(stmt, fal.ii, l, constant);
        return l;
    }

    Local writeNullExpression(String methodId, Type type, SessionCounter session) {
        // introduce a new temporary variable
        FreshAssignLocal fal = newAssignForFreshLocal(methodId, "$null", type, session);
        Local l = fal.local;
        writeAssignNull(fal.ii, l);
        return l;
    }

    Local writeNumConstantExpression(String methodId, NumericConstant constant,
                                     Type explicitType, SessionCounter session) {
        Type constantType = (explicitType == null) ? constant.getType() : explicitType;
        // introduce a new temporary variable
        FreshAssignLocal fal = newAssignForFreshLocal(methodId, "$numconstant", constantType, session);
        Local l = fal.local;
        writeAssignNumConstant(fal.ii, l, constant);
        return l;
    }

    Local writeClassConstantExpression(String methodId, ClassConstant constant, SessionCounter session) {
        ClassConstantInfo info = new ClassConstantInfo(constant);
        // introduce a new temporary variable
        FreshAssignLocal fal = info.isMethodType ?
            newAssignForFreshLocal(methodId, "$methodtypeconstant", RefType.v("java.lang.invoke.MethodType"), session) :
            newAssignForFreshLocal(methodId, "$classconstant", RefType.v("java.lang.Class"), session);
        Local l = fal.local;
        writeAssignClassConstant(fal.ii, l, info);
        return l;
    }

    Local writeMethodHandleConstantExpression(String methodId, MethodHandle constant, SessionCounter session) {
        // introduce a new temporary variable
        FreshAssignLocal fal = newAssignForFreshLocal(methodId, "$mhandleconstant", RefType.v("java.lang.invoke.MethodHandle"), session);
        Local l = fal.local;
        writeAssignMethodHandleConstant(fal.ii, l, constant);
        return l;
    }

    private Local writeMethodTypeConstantExpression(InstrInfo ii, DoopAddons.MethodType constant, SessionCounter session) {
        // introduce a new temporary variable
        FreshAssignLocal fal = newAssignForFreshLocal(ii.methodId, "$methodtypeconstant", RefType.v("java.lang.invoke.MethodType"), session);
        Local l = fal.local;
        writeAssignMethodTypeConstant(fal.ii, l, constant);
        return l;
    }

    private Value writeActualParam(Stmt stmt, InstrInfo ii, InvokeExpr expr, SessionCounter session, Value v, int idx) {
        if (v instanceof StringConstant)
            return writeStringConstantExpression(stmt, ii.methodId, (StringConstant) v, session);
        else if (v instanceof ClassConstant)
            return writeClassConstantExpression(ii.methodId, (ClassConstant) v, session);
        else if (v instanceof NumericConstant)
            return writeNumConstantExpression(ii.methodId, (NumericConstant) v, null, session);
        else if (v instanceof MethodHandle)
            return writeMethodHandleConstantExpression(ii.methodId, (MethodHandle) v, session);
        else if (v instanceof NullConstant) {
            // Giving the type of the formal argument to be used in the creation of
            // temporary var for the actual argument (whose value is null).
            Type argType = expr.getMethodRef().getParameterType(idx);
            return writeNullExpression(ii.methodId, argType, session);
        } else if (v instanceof Constant) {
            DoopAddons.MethodType mt = DoopAddons.methodType(v);
            if (mt != null)
                return writeMethodTypeConstantExpression(ii, mt, session);
            else
                throw new RuntimeException("Value has unknown constant type: " + v);
        } else if (!(v instanceof JimpleLocal))
            System.err.println("WARNING: value has unknown non-constant type: " + v.getClass().getName());
        return v;
    }

    private void writeActualParams(Stmt stmt, InstrInfo ii, InvokeExpr expr,
                                   String invokeExprRepr, SessionCounter session) {
        String methodId = ii.methodId;
        int count = expr.getArgCount();
        for (int i = 0; i < count; i++) {
            // Soot >= 3.1.0 (b935b169dd7, 2018) gives invokedynamic arguments in
            // bytecode order; un-reversing them here swapped e.g. the captured
            // receiver and the next captured value of instance lambdas.
            Value arg = expr.getArg(i);
            Value v = writeActualParam(stmt, ii, expr, session, arg, i);
            if (v instanceof Local)
                writeActualParam(i, invokeExprRepr, _rep.local(methodId, (Local)v));
            else
                throw new RuntimeException("Actual parameter is not a local: " + v + " " + v.getClass());
        }
        if (expr instanceof DynamicInvokeExpr) {
            DynamicInvokeExpr di = (DynamicInvokeExpr)expr;
            for (int j = 0; j < di.getBootstrapArgCount(); j++) {
                Value v = di.getBootstrapArg(j);
                if (v instanceof Constant) {
                    Value vConst = writeActualParam(stmt, ii, expr, session, v, j);
                    if (vConst instanceof Local) {
                        Local l = (Local) vConst;
                        _db.add(BOOTSTRAP_PARAMETER, str(j), invokeExprRepr, _rep.local(methodId, l));
                    } else
                        throw new RuntimeException("Unknown actual parameter: " + v + " of type " + v.getClass().getName());
                } else
                    throw new RuntimeException("Found non-constant argument to bootstrap method: " + di);
            }
        }
    }

    String writeInvoke(SootMethod inMethod, Stmt stmt, InstrInfo ii, SessionCounter session) {
        InvokeExpr expr = stmt.getInvokeExpr();
        String insn = _rep.invoke(inMethod, expr, session);
        return writeInvokeHelper(insn, stmt, ii, expr, session);
    }

    private String writeInvokeHelper(String insn, Stmt stmt, InstrInfo ii,
                                     InvokeExpr expr, SessionCounter session) {
        writeActualParams(stmt, ii, expr, insn, session);

        SootMethodRef exprMethodRef = expr.getMethodRef();
        String simpleName = Representation.simpleName(exprMethodRef);
        String declClass = exprMethodRef.getDeclaringClass().getName();

        LineNumberTag tag = (LineNumberTag) stmt.getTag("LineNumberTag");
        if (tag != null)
            _db.add(METHOD_INV_LINE, insn, str(tag.getLineNumber()));

        String methodId = ii.methodId;
        if (expr instanceof DynamicInvokeExpr)
            writeDynamicInvoke((DynamicInvokeExpr) expr, ii.index, insn, methodId);
        else {
            String methodSig = invokeMethodSig(insn, declClass, simpleName, exprMethodRef, expr);
            ensureMethodFact(expr);
            if (expr instanceof StaticInvokeExpr)
                _db.add(STATIC_METHOD_INV, insn, str(ii.index), methodSig, methodId);
            else if (expr instanceof VirtualInvokeExpr || expr instanceof InterfaceInvokeExpr)
                _db.add(VIRTUAL_METHOD_INV, insn, str(ii.index), methodSig, _rep.local(methodId, (Local) ((InstanceInvokeExpr) expr).getBase()), methodId);
            else if (expr instanceof SpecialInvokeExpr)
                _db.add(SPECIAL_METHOD_INV, insn, str(ii.index), methodSig, _rep.local(methodId, (Local) ((InstanceInvokeExpr) expr).getBase()), methodId);
            else
                throw new RuntimeException("Cannot handle invoke expr: " + expr);
        }

        return insn;
    }

    // Special handling for polymorphic-signature methods.
    private String invokeMethodSig(String insn, String declClass, String simpleName, SootMethodRef exprMethodRef, InvokeExpr expr) {
        if (!simpleName.equals("<init>") && DoopAddons.polymorphicHandling(declClass, simpleName)) {
            _db.add(POLYMORPHIC_INVOCATION, insn, simpleName);
            return Representation.signature(exprMethodRef);
        } else
            return _rep.signature(expr.getMethod());
    }

    // The invoked method may have been resolved to a receiver type that only
    // inherits it (e.g. a method reference whose declaring class does not
    // declare the method itself). Such a SootMethod is never visited by
    // FactGenerator.generate(), so no _Method fact is emitted for its signature
    // and the logic cannot derive the invocation's simple name/descriptor for
    // dispatch. Emit the fact here when needed.
    private void ensureMethodFact(InvokeExpr expr) {
        if (expr instanceof DynamicInvokeExpr)
            return;
        SootMethod m;
        try {
            m = expr.getMethod();
        } catch (RuntimeException e) {
            return;
        }
        SootClass dc = m.getDeclaringClass();
        // The resolved SootMethod may itself be a phantom placeholder that Soot
        // attached to a real class (e.g. an invokeinterface whose ref class only
        // inherits the method): FactGenerator.generate() skips phantom methods,
        // so no _Method fact would ever be emitted for this signature.
        // Alternatively it can be an unresolved-call stub synthesized by Soot
        // (createUnresolvedErrorMethod: a concrete method whose body only throws
        // NoSuchMethodError) and attached to its declaring class during body
        // conversion. (Methods Soot attaches during body conversion are
        // declared by the declarations pass, which runs after all bodies.)
        if (m.isPhantom() || dc.isPhantom() || !dc.declaresMethod(m.getSubSignature()) || isUnresolvedCallStub(m)) {
            // No body will ever be generated for such a placeholder: mark it
            // abstract so the logic cannot select it as a dispatch target
            // (MethodImplemented excludes abstract).
            writeMethodModifier(writeMethod(m), "abstract");
        }
    }

    // True when this method is a stand-in synthesized by Soot for an
    // unresolvable call: a concrete method whose body only throws
    // NoSuchMethodError. Such stubs are attached to their declaring class
    // during body conversion and may postdate that class's fact-generation
    // pass, so they would otherwise never get a _Method fact.
    private static boolean isUnresolvedCallStub(SootMethod m) {
        try {
            if (m.isAbstract() || m.isNative() || !m.hasActiveBody())
                return false;
            String body = m.getActiveBody().getUnits().toString();
            return body.contains("NoSuchMethodError") && body.contains("does not exist!");
        } catch (Throwable t) {
            return false;
        }
    }

    private String getBootstrapSig(DynamicInvokeExpr di) {
        SootMethodRef bootstrapMeth = di.getBootstrapMethodRef();
        if (bootstrapMeth.getDeclaringClass().isPhantom()) {
            String bootstrapSig = Representation.signature(bootstrapMeth);
            phantoms.reportPhantom("Bootstrap method", bootstrapSig);
            _db.add(PHANTOM_METHOD, bootstrapSig);
            return bootstrapSig;
        } else
            return _rep.signature(bootstrapMeth.resolve());
    }

    private void writeDynamicInvoke(DynamicInvokeExpr di, int index, String insn, String methodId) {
        SootMethodRef dynInfo = di.getMethodRef();
        SigInfo dynSig = new SigInfo(dynInfo, false);  // bytecode order, like the arguments (see writeActualParams)
        for (int pIdx = 0; pIdx < dynSig.arity; pIdx++)
            writeInvokedynamicParameterType(insn, pIdx, dynInfo.getParameterType(pIdx).toString());
        writeInvokedynamic(insn, index, getBootstrapSig(di), dynInfo.getName(), dynSig.retType, dynSig.arity, dynSig.paramTypes, di.getHandleTag(), methodId);
    }

    private Value writeImmediate(Stmt stmt, String methodId,
                                 Value v, Type vType, SessionCounter session) {
        if (v instanceof Constant) {
            if (v instanceof StringConstant)
                v = writeStringConstantExpression(stmt, methodId, (StringConstant) v, session);
            else if (v instanceof ClassConstant)
                v = writeClassConstantExpression(methodId, (ClassConstant) v, session);
            else if (v instanceof NumericConstant)
                v = writeNumConstantExpression(methodId, (NumericConstant) v, vType, session);
            else
                System.err.println("ERROR: unknown type of immediate: " + v.getClass());
        }
        return v;
    }

    void writeAssignBinop(InstrInfo ii, Local left, BinopExpr right) {
        String methodId = ii.methodId;
        String insn = ii.insn;
        writeAssignBinop(insn, ii.index, _rep.local(methodId, left), methodId);

        if (right instanceof AddExpr)
            writeOperatorAt(insn, "+");
        else if (right instanceof SubExpr)
            writeOperatorAt(insn, "-");
        else if (right instanceof MulExpr)
            writeOperatorAt(insn, "*");
        else if (right instanceof DivExpr)
            writeOperatorAt(insn, "/");
        else if (right instanceof RemExpr)
            writeOperatorAt(insn, "%");
        else if (right instanceof AndExpr)
            writeOperatorAt(insn, "&");
        else if (right instanceof OrExpr)
            writeOperatorAt(insn, "|");
        else if (right instanceof XorExpr)
            writeOperatorAt(insn, "^");
        else if (right instanceof ShlExpr)
            writeOperatorAt(insn, "<<");
        else if (right instanceof ShrExpr)
            writeOperatorAt(insn, ">>");
        else if (right instanceof UshrExpr)
            writeOperatorAt(insn, ">>>");
        else if (right instanceof CmpExpr)
            writeOperatorAt(insn, "cmp");
        else if (right instanceof CmplExpr)
            writeOperatorAt(insn, "cmpl");
        else if (right instanceof CmpgExpr)
            writeOperatorAt(insn, "cmpg");
        else
            writeOperatorAt(insn, "??");

        if (right.getOp1() instanceof Local) {
            Local op1 = (Local) right.getOp1();
            writeAssignOperFrom(insn, L_OP, _rep.local(methodId, op1));
        } else if (right.getOp1() instanceof NumericConstant) {
            NumericConstant cons = (NumericConstant) right.getOp1();
            writeAssignOperFromConstant(insn, L_OP, cons.toString());
        }

        if (right.getOp2() instanceof Local) {
            Local op2 = (Local) right.getOp2();
            writeAssignOperFrom(insn, R_OP, _rep.local(methodId, op2));
        } else if (right.getOp2() instanceof NumericConstant) {
            NumericConstant cons = (NumericConstant) right.getOp2();
            writeAssignOperFromConstant(insn, R_OP, cons.toString());
        }
    }

    void writeAssignUnop(InstrInfo ii, Local left, UnopExpr right) {
        String methodId = ii.methodId;
        String insn = ii.insn;
        writeAssignUnop(insn, ii.index, _rep.local(methodId, left), methodId);

        if (right instanceof LengthExpr)
            writeOperatorAt(insn, "len");
        else if (right instanceof NegExpr)
            writeOperatorAt(insn, "~");
        else
            writeOperatorAt(insn, "??");

        if (right.getOp() instanceof Local) {
            Local op = (Local) right.getOp();
            writeAssignOperFrom(insn, L_OP, _rep.local(methodId, op));
        } else if (right.getOp() instanceof NumericConstant) {
            NumericConstant cons = (NumericConstant) right.getOp();
            writeAssignOperFromConstant(insn, L_OP, cons.toString());
        }
    }

    void writeAssignInstanceOf(InstrInfo ii, Local to, Local from, Type t) {
        String methodId = ii.methodId;
        _db.add(ASSIGN_INSTANCE_OF, ii.insn, str(ii.index), _rep.local(methodId, from), _rep.local(methodId, to), writeType(t), methodId);
    }

    void writeAssignPhantomInvoke(InstrInfo ii) {
        _db.add(ASSIGN_PHANTOM_INVOKE, ii.insn, str(ii.index), ii.methodId);
    }

    void writeBreakpointStmt(InstrInfo ii) {
        _db.add(BREAKPOINT_STMT, ii.insn, str(ii.index), ii.methodId);
    }

    void writeFieldInitialValue(SootField f) {
        String fieldId = _rep.signature(f);
        List<Tag> tagList = f.getTags();
        for (Tag tag : tagList)
            if (tag instanceof ConstantValueTag) {
                String val = ((ConstantValueTag)tag).getConstant().toString();
                _db.add(FIELD_INITIAL_VALUE, fieldId, val);
                // Put constant in appropriate "raw" input facts.
                String tagType = null;
                if (tag instanceof IntegerConstantValueTag)
                    tagType = "int";
                else if (tag instanceof DoubleConstantValueTag)
                    tagType = "double";
                else if (tag instanceof LongConstantValueTag)
                    tagType = "long";
                else if (tag instanceof FloatConstantValueTag)
                    tagType = "float";
                if (tagType != null) {
                    // Trim last non-digit qualifier (e.g. 'L' in long constants).
                    int len = val.length();
                    if (!Character.isDigit(val.charAt(len-1)))
                        val = val.substring(0, len-1);
                    writeNumConstantRaw(val, tagType);
                } else if (tag instanceof StringConstantValueTag) {
                    writeStringConstant(val);
                } else
                    System.err.println("Unsupported field tag " + tag.getClass());
            }
    }

    public void writePreliminaryFacts(Collection<SootClass> classes,
                                      BasicJavaSupport java, boolean debug) {
        classes.stream().filter(SootClass::isApplicationClass).forEachOrdered(this::writeApplicationClass);
        writePreliminaryFacts(java, debug);
    }

    boolean checkAndRegisterPhantom(Object phantom) {
        if (seenPhantoms.contains(phantom))
            return true;

        seenPhantoms.add(phantom);
        return false;
    }

    @Override
    public void writeLastFacts(BasicJavaSupport java) {
        super.writeLastFacts(java);
        phantoms.showPhantomInfo();
    }

    static class SigInfo {
        final int arity;
        final String retType;
        final String paramTypes;
        SigInfo(SootMethodInterface ref, boolean reverse) {
            List<Type> paramTypes = Collections.emptyList();
            if (ref != null)
                paramTypes = ref.getParameterTypes();
            if (reverse)
                paramTypes = Lists.reverse(paramTypes);

            this.arity = paramTypes.size();
            if (ref !=null )
                this.retType = ref.getReturnType().toString();
            else
                this.retType = "Null return type "  + UUID.randomUUID();

            StringJoiner joiner = new StringJoiner(",");
            paramTypes.forEach(p -> joiner.add(p.toString()));
            this.paramTypes = joiner.toString();
        }
    }

}
