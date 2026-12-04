package org.clyze.doop.common;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;
import org.apache.log4j.Logger;
import org.clyze.doop.common.scanner.antlr.GenericTypeLexer;
import org.clyze.doop.common.scanner.antlr.GenericTypeParser;
import org.clyze.doop.common.scanner.antlr.PrintVisitor;

import static org.clyze.doop.common.FactEncoders.encodeStringConstant;
import static org.clyze.doop.common.PredicateFile.*;

/**
 * Common functionality that a fact writer for Java bytecode can reuse.
 */
public abstract class JavaFactWriter {

    protected static final String L_OP = "1";
    protected static final String R_OP = "2";
    protected final Database _db;
    protected final boolean _extractMoreStrings;
    private final boolean _writeArtifactsMap;
    private final boolean _regMethods;
    private final Set<String> methodStrings;
    private final Logger logger = Logger.getLogger(getClass());

    protected JavaFactWriter(Database db, Parameters params) {
        this._db = db;
        this._extractMoreStrings = params._extractMoreStrings;
        this._writeArtifactsMap = params._writeArtifactsMap;
        this._regMethods = params._scanNativeCode;
        this.methodStrings = _regMethods ? ConcurrentHashMap.newKeySet() : null;
    }

    public Set<String> getMethodStrings() {
        return methodStrings;
    }

    public static String str(int i) {
        return String.valueOf(i);
    }

    protected String writeStringConstant(String constant) {
        String raw = encodeStringConstant(constant);

        String result;
        if(raw.length() <= 256)
            result = raw;
        else
            result = "<<HASH:" + raw.hashCode() + ">>";

        _db.add(STRING_RAW, result, raw);
        _db.add(STRING_CONST, result);

        return result;
    }

    @SuppressWarnings("unused")
    protected String hashMethodNameIfLong(String methodRaw) {
        if (methodRaw.length() <= 1024)
            return methodRaw;
        else
            return "<<METHOD HASH:" + methodRaw.hashCode() + ">>";
    }

    private void writeClassArtifact(String artifact, String className, String subArtifact, int size) {
        _db.add(CLASS_ARTIFACT, artifact, className, subArtifact, str(size));
    }

    /** The artifacts that are the platform (the JDK, android.jar): not inputs, not libraries. */
    private void writePlatformArtifacts(BasicJavaSupport java, ArtifactScanner artScanner) {
        for (String lib : new TreeSet<>(java.getPlatformLibs()))
            _db.add(PLATFORM_ARTIFACT, artScanner.artifactName(lib));
    }

    private void writePackageArtifact(String artifact, Set<String> packageNames) {
        for (String packageName : packageNames) {
            _db.add(PACKAGE_ARTIFACT, artifact, packageName);
        }
    }

    private static String extractPackageName(String className) {
        int lastDotIndex = className.lastIndexOf('.');
        if (lastDotIndex == -1) {
            return null;
        }
        else {
            return className.substring(0, lastDotIndex);
        }
    }

    private void writeProperty(String path, String key, String value) {
        String pathId = writeStringConstant(path);
        String keyId = writeStringConstant(key);
        String valueId = writeStringConstant(value);
        _db.add(PROPERTIES, pathId, keyId, valueId);
    }

    protected void writeMethodHandleConstant(String heap, String method,
                                             String retType, String paramTypes,
                                             int arity) {
        _db.add(METHOD_HANDLE_CONSTANT, heap, method, retType, paramTypes, str(arity));
    }

    protected void writeFormalParam(String methodId, String var, String type, int i) {
        _db.add(FORMAL_PARAM, str(i), methodId, var);
        writeLocal(var, type, methodId);
    }

    protected void writeThisVar(String methodId, String thisVar, String type) {
        _db.add(THIS_VAR, methodId, thisVar);
        writeLocal(thisVar, type, methodId);
    }

    public void writeApplication(String applicationName) {
        _db.add(ANDROID_APPLICATION, applicationName);
    }

    public void writeActivity(String activity) {
        _db.add(ACTIVITY, activity);
    }

    public void writeService(String service) {
        _db.add(SERVICE, service);
    }

    public void writeContentProvider(String contentProvider) {
        _db.add(CONTENT_PROVIDER, contentProvider);
    }

    public void writeBroadcastReceiver(String broadcastReceiver) {
        _db.add(BROADCAST_RECEIVER, broadcastReceiver);
    }

    public void writeAndroidCallbackMethodName(String callbackMethodName) {
        _db.add(ANDROID_CALLBACK_METHOD_NAME, callbackMethodName);
    }

    public void writeLayoutControl(Integer id, String viewClassName, Integer parentID, String appRId, String androidRId) {
        _db.add(LAYOUT_CONTROL, id.toString(), viewClassName, parentID.toString());
    }

    public void writeSensitiveLayoutControl(Integer id, String viewClassName, Integer parentID) {
        _db.add(SENSITIVE_LAYOUT_CONTROL, id.toString(), viewClassName, parentID.toString());
    }

    public void writeNumConstantRaw(String val, String valType) {
        _db.add(NUM_CONSTANT_RAW, val, valType);
    }

    /**
     * Writes preliminary facts (properties, XML data), which do not need
     * parsing code inputs.
     * @param java     the Java support object
     * @param debug    debug flag
     */
    public void writePreliminaryFacts(BasicJavaSupport java, boolean debug) {
        PropertyProvider propertyProvider = java.getPropertyProvider();

        // Read all stored properties files
        for (Map.Entry<String, Properties> entry : propertyProvider.getProperties().entrySet()) {
            String path = entry.getKey();
            Properties properties = entry.getValue();

            for (String propertyName : properties.stringPropertyNames()) {
                String propertyValue = properties.getProperty(propertyName);
                writeProperty(path, propertyName, propertyValue);
            }
        }

        generateFactsForXML(_db, java.xmlRoots, debug);
    }

    /**
     * Translate XML files to facts.
     *
     * @param db        the database object to use for output
     * @param xmlRoots  the root directories containing XML files
     * @param debug     debug flag
     */
    private void generateFactsForXML(Database db, Iterable<String> xmlRoots,
                                     boolean debug) {
        // The output directory (the parent of the "decode" directories)
        String outDir = db.getDirectory();
        for (String xmlRoot : xmlRoots) {
            logger.info("Processing XML files in directory: " + xmlRoot);
            XMLFactGenerator.processDir(new File(xmlRoot), db, outDir, debug);
        }
    }

    /**
     * Last step of writing facts, after all classes have been processed.
     *
     * @param java  the object supporting basic Java functionality
     */
    public void writeLastFacts(BasicJavaSupport java) {
        ArtifactScanner artScanner = java.getArtifactScanner();
        Map<String, Set<ArtifactEntry>> artifactToClassMap = artScanner.getArtifactToClassMap();
        Set<GenericFieldInfo> genericFields = artScanner.getGenericFields();
        if (_writeArtifactsMap) {
            Map<String, Set<String>> packagesByArtifact = new LinkedHashMap<>();
            System.out.println("Generating artifact-to-class and artifact-to-package maps for " + artifactToClassMap.size() + " artifacts.");
            for (String artifact : artifactToClassMap.keySet()) {
                for (ArtifactEntry ae : artifactToClassMap.get(artifact)) {
                    String packageName = extractPackageName(ae.className);
                    if (packageName != null) {
                        Set<String> packageNames = packagesByArtifact.computeIfAbsent(artifact, k -> new LinkedHashSet<>());
                        packageNames.add(packageName);
                    }
                    writeClassArtifact(artifact, ae.className, ae.subArtifact, ae.size);
                }
            }

            for (String artifact: packagesByArtifact.keySet()) {
                Set<String> packageNames = packagesByArtifact.get(artifact);
                writePackageArtifact(artifact, packageNames);
            }
        }

        writePlatformArtifacts(java, artScanner);
        writeGenericFields(genericFields);
        artifactToClassMap.clear();
    }

    protected void writeMethodDeclaresException(String methodId, String exceptionType) {
        _db.add(METHOD_DECL_EXCEPTION, exceptionType, methodId);
    }

    protected void writeGenericFields(Iterable<GenericFieldInfo> genericFields) {
        for (GenericFieldInfo fi : genericFields) {
            if (!fi.type.contains("extends") && !fi.type.contains("super")) {
                try {
                    GenericTypeLexer lexer = new GenericTypeLexer(CharStreams.fromFileName(fi.type));
                    GenericTypeParser parser = new GenericTypeParser(new CommonTokenStream(lexer));
                    ParseTree parseTree = parser.type();
                    PrintVisitor printVisitor = new PrintVisitor(_db);
                    printVisitor.visit(parseTree);
                } catch (java.io.IOException e) {
                    e.printStackTrace();
                }
            }
            _db.add(GENERIC_FIELD, "<" + fi.definingClass + ": " + fi.type + " " + fi.name + ">", fi.definingClass, fi.name, fi.type);
        }
    }
    //_db.add(GENERIC_FIELD_TYPE, fieldInfo.definingClass, fieldInfo.name,


    protected void writePhantomType(String t) {
        _db.add(PHANTOM_TYPE, t);
    }

    protected void writePhantomMethod(String sig) {
        _db.add(PHANTOM_METHOD, sig);
    }

    protected void writeLocal(String local, String type, String method) {
        _db.add(VAR_TYPE, local, type);
        writeVarDeclaringMethod(local, method);
    }

    protected void writeVarDeclaringMethod(String local, String method) {
        _db.add(VAR_DECLARING_METHOD, local, method);
    }

    protected void writeArrayTypes(String arrayType, String componentType) {
        _db.add(ARRAY_TYPE, arrayType);
        _db.add(COMPONENT_TYPE, arrayType, componentType);
    }

    protected void writeAssignUnop(String insn, int index, String local, String methId) {
        _db.add(ASSIGN_UNOP, insn, str(index), local, methId);
    }

    protected void writeClassModifier(String c, String modifier) {
        _db.add(CLASS_MODIFIER, modifier, c);
    }

    protected void writeOperatorAt(String insn, String op) {
        _db.add(OPERATOR_AT, insn, op);
    }

    protected void writeIf(String insn, int index, int indexTo, String methodId) {
        _db.add(IF, insn, str(index), str(indexTo), methodId);
    }

    protected void writeIfConstant(String insn, String branch, String cons) {
        _db.add(IF_CONSTANT, insn, branch, cons);
    }

    protected void writeIfVar(String insn, String branch, String local) {
        _db.add(IF_VAR, insn, branch, local);
    }

    protected void writeDummyIfVar(String insn, String local) {
        _db.add(DUMMY_IF_VAR, insn, local);
    }

    protected void writeAssignBinop(String insn, int index, String local, String methodId) {
        _db.add(ASSIGN_BINOP, insn, str(index), local, methodId);
    }

    protected void writeAssignOperFrom(String insn, String branch, String local) {
        _db.add(ASSIGN_OPER_FROM, insn, branch, local);
    }

    protected void writeAssignOperFromConstant(String insn, String branch, String value) {
        _db.add(ASSIGN_OPER_FROM_CONSTANT, insn, branch, value);
    }

    protected void writeInvokedynamic(String insn, int index, String bootSig, String dynName, String dynRetType, int dynArity, String dynParamTypes, int tag, String methodId) {
        _db.add(DYNAMIC_METHOD_INV, insn, str(index), bootSig, dynName, dynRetType, str(dynArity), dynParamTypes, str(tag), methodId);
        // Make dynamic name and method type available to the analysis as string constants.
        writeStringConstant(dynName);
        writeStringConstant(dynRetType + dynParamTypes);
    }

    protected void writeInvokedynamicParameterType(String insn, int paramIndex, String type) {
        _db.add(DYNAMIC_METHOD_INV_PARAM_TYPE, insn, str(paramIndex), type);
    }

    protected void writeAssignLocal(String insn, int index, String from, String to, String methodId) {
        _db.add(ASSIGN_LOCAL, insn, str(index), from, to, methodId);
    }

    protected void writeActualParam(int index, String invo, String var) {
        _db.add(ACTUAL_PARAMETER, str(index), invo, var);
    }

    /**
     * Write a method type constant.
     *
     * @param retType     the return type of the method type
     * @param paramTypes  the parameter types of the method type
     * @param params      a String representation of the parameter
     *                    types (if null, it is reconstructed)
     */
    protected void writeMethodTypeConstant(String retType, String[] paramTypes,
                                           String params) {
        if (params == null)
            params = concatenate(paramTypes);
        String mt = "(" + params + ")" + retType;
        int arity = paramTypes.length;
        for (int idx = 0; idx < arity; idx++)
            _db.add(METHOD_TYPE_CONSTANT_PARAM, mt, str(idx), paramTypes[idx]);
        _db.add(METHOD_TYPE_CONSTANT, mt, str(arity), retType, params);
    }

    protected String concatenate(String[] elems) {
        int num = elems.length;
        if (num == 0)
            return "";
        StringBuilder sb = new StringBuilder(elems[0]);
        for (int idx = 1; idx < num; idx++) {
            sb.append(',');
            sb.append(elems[idx]);
        }
        return sb.toString();
    }

    /**
     * Write a method type constant given as a string representation.
     *
     * @param mt     the method type (such as "(java.lang.Object,int)void")
     */
    protected void writeMethodTypeConstant(String mt) {
        int rParen = mt.indexOf(")");
        if (mt.startsWith("(") && (rParen != -1)) {
            String retType = mt.substring(rParen + 1);
            // We write out the parameters part of the signature without the
            // parentheses, so that types can be added at both ends.
            String params = mt.substring(1, rParen);
            String[] paramTypes = params.split(",");
            writeMethodTypeConstant(retType, paramTypes, params);
        } else
            System.err.println("WARNING: cannot process method type " + mt);
    }

    protected void writeMethodAnnotation(String method, String annotationType) {
        _db.add(METHOD_ANNOTATION, method, annotationType);
    }

    protected void writeClassHeap(String heap, String className) {
        _db.add(CLASS_HEAP, heap, className);
        if (_extractMoreStrings)
            writeStringConstant(className);
    }

    protected void writeExceptionHandler(String insn, String method, int index,
                                         String type, int begin, int end) {
        _db.add(EXCEPTION_HANDLER, insn, method, str(index), type, str(begin), str(end));
    }

    protected void writeExceptionHandlerFormal(String insn, String var) {
        _db.add(EXCEPTION_HANDLER_FORMAL_PARAM, insn, var);
    }

    protected void writeExceptionHandlerPrevious(String currInsn, String prevInsn) {
        _db.add(EXCEPT_HANDLER_PREV, currInsn, prevInsn);
    }

    public void writeAppPackage(String appPackage) {
        _db.add(APP_PACKAGE, appPackage);
    }

    public void writePhantomTypes(Iterable<String> phantomTypes) {
        for (String s : phantomTypes) {
            System.out.println("Phantom type: " + s);
            writePhantomType(s);
        }
    }

    public void writePhantomMethods(Iterable<String> phantomMethods) {
        for (String m : phantomMethods) {
            System.out.println("Phantom method: " + m);
            writePhantomMethod(m);
        }
    }

    /**
     * Mark polymorphic methods. This currently recognizes a fixed
     * list of methods.
     *
     * @param declClass    the declaring class of the target method
     * @param simpleName   the name of the method
     *
     * @return true        if the method is polymorphic, false otherwise
     */
    public static boolean polymorphicHandling(String declClass, String simpleName) {
        return (declClass.equals("java.lang.invoke.MethodHandle") &&
                (simpleName.equals("invoke") || simpleName.equals("invokeExact") ||
                        simpleName.equals("invokeBasic")));
    }

    /**
     * Write an annotation element.
     *
     * @param annotationKind   the kind of the construct annotated by the annotation
     *                         (for example, "method" or "type")
     * @param annotatedElement the element annotated (for example, a method ID)
     * @param parentId         the ID of the parent element
     * @param thisId           the ID of this element
     * @param name             the name of this element (may be null)
     * @param value1           the value of this element
     * @param value2           an extra value (for some annotation types) or null
     */
    protected void writeAnnotationElement(String annotationKind, String annotatedElement, String parentId, String thisId, String name, String value1, String value2) {
        if (name == null)
            name = "-";
        if (value2 == null)
            value2 = "-";
        _db.add(ANNOTATION_ELEMENT, annotationKind, annotatedElement, parentId, thisId, name, value1, value2);
    }

    /**
     * Write one value of an annotation element, together with the annotation it belongs to.
     *
     * @param kind       what is annotated: "type", "method", "field", "param", or
     *                   "annotation" for a nested annotation
     * @param annotated  the annotated class, method, field, parameter
     *                   ("&lt;method&gt;::parameter#i") or nested annotation id
     * @param annotation the annotation type
     * @param element    the element name (also for array values)
     * @param index      the position in an array value, or -1 for a single value
     * @param valueKind  string, class, enum, annotation, boolean, int, long, char, byte, short, float or double
     * @param value      the value (for annotation: the id of the nested annotation)
     * @param extra      the enum type, the nested annotation type, or null
     */
    protected void writeAnnotationValue(String kind, String annotated, String annotation, String element,
                                        int index, String valueKind, String value, String extra) {
        _db.add(ANNOTATION_VALUE, kind, annotated, annotation, element, str(index), valueKind, value, extra == null ? "-" : extra);
    }

    /** A parameter name from the MethodParameters attribute (javac -parameters). */
    protected void writeParamName(String methodId, int index, String name) {
        _db.add(PARAM_NAME, methodId, str(index), name);
    }

    /** A parameter name from the LocalVariableTable attribute (javac -g). */
    protected void writeParamDebugName(String methodId, int index, String name) {
        _db.add(PARAM_DEBUG_NAME, methodId, str(index), name);
    }

    // ------------------------------------------------------------------
    // Generic signatures
    // ------------------------------------------------------------------

    /** Generic types and arrays already written (each is written once). */
    private final Set<String> writtenGenericTypes = ConcurrentHashMap.newKeySet();

    /**
     * Write the generic signature of a class: its type parameters with their bounds
     * and its superclass and interfaces with their type arguments.
     *
     * @param classId   the class
     * @param signature the Signature attribute of the class
     * @param typeVars  gives the id of a type variable used in the signature ("C::T")
     */
    protected void writeClassGenericSignature(String classId, String signature, java.util.function.Function<String, String> typeVars) {
        GenericSignatures.Signature sig = GenericSignatures.parseClass(signature);
        writeTypeParameters(TYPE_TYPE_PARAMETER, classId, sig.typeParams, typeVars);
        if (sig.superclass != null)
            _db.add(TYPE_GENERIC_SUPER_TYPE, classId, writeGenericType(sig.superclass, typeVars));
        for (GenericSignatures.TypeExpr i : sig.interfaces)
            _db.add(TYPE_GENERIC_SUPER_TYPE, classId, writeGenericType(i, typeVars));
    }

    /** Write the generic type of a field (from its Signature attribute). */
    protected void writeFieldGenericSignature(String fieldId, String signature, java.util.function.Function<String, String> typeVars) {
        GenericSignatures.Signature sig = GenericSignatures.parseField(signature);
        _db.add(FIELD_GENERIC_TYPE, fieldId, writeGenericType(sig.fieldType, typeVars));
    }

    /**
     * Write the generic signature of a method: its type parameters, its return type
     * and its parameter types. Parameter types are written only when the signature
     * lists as many parameters as the method has, since javac leaves synthetic
     * parameters (such as the outer object of an inner class constructor) out of it.
     */
    protected void writeMethodGenericSignature(String methodId, String signature, int paramCount,
                                               java.util.function.Function<String, String> typeVars) {
        GenericSignatures.Signature sig = GenericSignatures.parseMethod(signature);
        writeTypeParameters(METHOD_TYPE_PARAMETER, methodId, sig.typeParams, typeVars);
        if (sig.returnType != null)
            _db.add(METHOD_GENERIC_RETURN_TYPE, methodId, writeGenericType(sig.returnType, typeVars));
        if (sig.params.size() == paramCount)
            for (int i = 0; i < paramCount; i++)
                _db.add(METHOD_GENERIC_PARAM_TYPE, methodId, str(i), writeGenericType(sig.params.get(i), typeVars));
    }

    /** The names of the type parameters a class or method signature declares. */
    public static List<String> typeParameterNames(String signature) {
        List<String> names = new ArrayList<>();
        for (GenericSignatures.TypeParam p : GenericSignatures.parseClass(signature).typeParams)
            names.add(p.name);
        return names;
    }

    private void writeTypeParameters(PredicateFile file, String ownerId, List<GenericSignatures.TypeParam> params,
                                     java.util.function.Function<String, String> typeVars) {
        for (int i = 0; i < params.size(); i++) {
            GenericSignatures.TypeParam p = params.get(i);
            String varId = ownerId + "::" + p.name;
            _db.add(TYPE_VARIABLE, varId, ownerId, p.name);
            _db.add(file, ownerId, str(i), varId);
            for (int j = 0; j < p.bounds.size(); j++)
                _db.add(TYPE_VARIABLE_BOUND, varId, str(j), writeGenericType(p.bounds.get(j), typeVars));
        }
    }

    /**
     * Write the rows of a type expression and return its id: a plain type keeps
     * its usual id ("int", "t.Gateway", "t.Gateway[]"), a type variable gets the id
     * the resolver gives ("C::T"), a parameterized type is written in Java form
     * ("java.util.Map&lt;java.lang.String,t.Gateway&gt;") and an array of a generic
     * type or type variable gets "[]" after its component's id.
     */
    private String writeGenericType(GenericSignatures.TypeExpr t, java.util.function.Function<String, String> typeVars) {
        if (t instanceof GenericSignatures.BaseType)
            return ((GenericSignatures.BaseType) t).name;
        if (t instanceof GenericSignatures.TypeVar)
            return typeVars.apply(((GenericSignatures.TypeVar) t).name);
        if (t instanceof GenericSignatures.ArrayOf) {
            GenericSignatures.TypeExpr component = ((GenericSignatures.ArrayOf) t).component;
            String componentId = writeGenericType(component, typeVars);
            String id = componentId + "[]";
            if (isGeneric(component) && writtenGenericTypes.add(id))
                _db.add(GENERIC_ARRAY, id, componentId);
            return id;
        }
        GenericSignatures.ClassOf c = (GenericSignatures.ClassOf) t;
        StringBuilder id = new StringBuilder();
        StringBuilder erasure = new StringBuilder();
        List<String> lastArgIds = new ArrayList<>();
        List<String> lastBounds = new ArrayList<>();
        for (int s = 0; s < c.segments.size(); s++) {
            GenericSignatures.Segment seg = c.segments.get(s);
            if (s > 0) {
                id.append('$');
                erasure.append('$');
            }
            id.append(seg.name);
            erasure.append(seg.name);
            lastArgIds.clear();
            lastBounds.clear();
            if (!seg.args.isEmpty()) {
                StringJoiner text = new StringJoiner(",", "<", ">");
                for (GenericSignatures.TypeArg a : seg.args) {
                    String argId = a.type == null ? "-" : writeGenericType(a.type, typeVars);
                    lastArgIds.add(argId);
                    lastBounds.add(a.bound);
                    switch (a.bound) {
                        case "*":       text.add("?"); break;
                        case "extends": text.add("? extends " + argId); break;
                        case "super":   text.add("? super " + argId); break;
                        default:        text.add(argId);
                    }
                }
                id.append(text);
            }
        }
        String typeId = id.toString();
        if (isGeneric(t) && writtenGenericTypes.add(typeId)) {
            _db.add(GENERIC_TYPE, typeId, erasure.toString());
            // Arguments of the innermost class; those of outer classes appear only in the id.
            for (int i = 0; i < lastArgIds.size(); i++)
                _db.add(GENERIC_TYPE_ARGUMENT, typeId, str(i), lastArgIds.get(i), lastBounds.get(i));
        }
        return typeId;
    }

    private static boolean isGeneric(GenericSignatures.TypeExpr t) {
        if (t instanceof GenericSignatures.TypeVar)
            return true;
        if (t instanceof GenericSignatures.ArrayOf)
            return isGeneric(((GenericSignatures.ArrayOf) t).component);
        if (t instanceof GenericSignatures.ClassOf)
            for (GenericSignatures.Segment s : ((GenericSignatures.ClassOf) t).segments)
                if (!s.args.isEmpty())
                    return true;
        return false;
    }

    /**
     * Map native Java methods to native code entry points. Based on
     * section "Resolving Native Method Names" in the JNI spec:
     * https://docs.oracle.com/javase/8/docs/technotes/guides/jni/spec/design.html
     *
     * Overloaded JNI names are computed later, in Datalog.
     */
    public void writeNativeMethodId(String methodId, String type, String name) {
        String jniMethodId = "Java_" + type.replaceAll("\\.", "_") + "_" + name;
        _db.add(NATIVE_METHOD_ID, methodId, jniMethodId);
    }

    protected void writeMethod(String methodId, String simpleName,
                               String paramsSig, String declType,
                               String retType, String jvmSig, String arity) {
        _db.add(METHOD, methodId, simpleName, paramsSig, declType, retType, jvmSig, arity);

        // If flag is set, register name+sig for later use (native scanner).
        if (_regMethods) {
            methodStrings.add(simpleName);
            methodStrings.add(jvmSig);
        }
    }
}
