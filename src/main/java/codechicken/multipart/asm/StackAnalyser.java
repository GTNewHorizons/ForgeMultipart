package codechicken.multipart.asm;

import java.util.Objects;

import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;

import scala.collection.Iterable;
import scala.collection.mutable.HashMap;
import scala.collection.mutable.ListBuffer;
import scala.collection.mutable.Map;

/** Symbolic operand stack and locals of one method, driven instruction by instruction. */
public class StackAnalyser {

    public static int width(Type t) {
        return t.getSize();
    }

    public static int width(String s) {
        return width(Type.getType(s));
    }

    public static int width(Iterable<Type> types) {
        int sum = 0;
        scala.collection.Iterator<Type> it = types.iterator();
        while (it.hasNext()) sum += width(it.next());
        return sum;
    }

    public abstract static class StackEntry {

        private final AbstractInsnNode insn;

        protected StackEntry(AbstractInsnNode insn) {
            this.insn = insn;
        }

        public AbstractInsnNode insn() {
            return insn;
        }

        public abstract Type getType();
    }

    public abstract static class LocalEntry {

        public abstract Type getType();
    }

    public static class This extends LocalEntry {

        private final Type owner;

        public This(Type owner) {
            this.owner = owner;
        }

        public Type owner() {
            return owner;
        }

        @Override
        public Type getType() {
            return owner;
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof This && Objects.equals(owner, ((This) other).owner);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(owner);
        }

        @Override
        public String toString() {
            return "This(" + owner + ")";
        }
    }

    public static class Param extends LocalEntry {

        private final int i;
        private final Type t;

        public Param(int i, Type t) {
            this.i = i;
            this.t = t;
        }

        public int i() {
            return i;
        }

        public Type t() {
            return t;
        }

        @Override
        public Type getType() {
            return t;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Param)) return false;
            Param o = (Param) other;
            return i == o.i && Objects.equals(t, o.t);
        }

        @Override
        public int hashCode() {
            return Objects.hash(i, t);
        }

        @Override
        public String toString() {
            return "Param(" + i + "," + t + ")";
        }
    }

    public static class Store extends LocalEntry {

        private final StackEntry e;
        private final AbstractInsnNode insn;

        public Store(StackEntry e, AbstractInsnNode insn) {
            this.e = e;
            this.insn = insn;
        }

        public StackEntry e() {
            return e;
        }

        public AbstractInsnNode insn() {
            return insn;
        }

        @Override
        public Type getType() {
            return e.getType();
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof Store && Objects.equals(e, ((Store) other).e);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(e);
        }

        @Override
        public String toString() {
            return "Store(" + e + ")";
        }
    }

    public static class Const extends StackEntry {

        private final Object c;

        public Const(Object c, AbstractInsnNode insn) {
            super(insn);
            this.c = c;
        }

        public Object c() {
            return c;
        }

        @Override
        public Type getType() {
            return StackAnalyserLogic.constType(this);
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Const)) return false;
            Const o = (Const) other;
            return Objects.equals(c, o.c);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) c);
        }

        @Override
        public String toString() {
            return "Const(" + c + ")";
        }
    }

    public static class Load extends StackEntry {

        private final LocalEntry e;

        public Load(LocalEntry e, AbstractInsnNode insn) {
            super(insn);
            this.e = e;
        }

        public LocalEntry e() {
            return e;
        }

        @Override
        public Type getType() {
            return e.getType();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Load)) return false;
            Load o = (Load) other;
            return Objects.equals(e, o.e);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) e);
        }

        @Override
        public String toString() {
            return "Load(" + e + ")";
        }
    }

    public static class UnaryOp extends StackEntry {

        private final int op;
        private final StackEntry e;

        public UnaryOp(int op, StackEntry e, AbstractInsnNode insn) {
            super(insn);
            this.op = op;
            this.e = e;
        }

        public int op() {
            return op;
        }

        public StackEntry e() {
            return e;
        }

        @Override
        public Type getType() {
            return e.getType();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof UnaryOp)) return false;
            UnaryOp o = (UnaryOp) other;
            return op == o.op && Objects.equals(e, o.e);
        }

        @Override
        public int hashCode() {
            return Objects.hash(op, (Object) e);
        }

        @Override
        public String toString() {
            return "UnaryOp(" + Integer.toString(op) + "," + e + ")";
        }
    }

    public static class BinaryOp extends StackEntry {

        private final int op;
        private final StackEntry e2;
        private final StackEntry e1;

        public BinaryOp(int op, StackEntry e2, StackEntry e1, AbstractInsnNode insn) {
            super(insn);
            this.op = op;
            this.e2 = e2;
            this.e1 = e1;
        }

        public int op() {
            return op;
        }

        public StackEntry e2() {
            return e2;
        }

        public StackEntry e1() {
            return e1;
        }

        @Override
        public Type getType() {
            return e1.getType();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof BinaryOp)) return false;
            BinaryOp o = (BinaryOp) other;
            return op == o.op && Objects.equals(e2, o.e2) && Objects.equals(e1, o.e1);
        }

        @Override
        public int hashCode() {
            return Objects.hash(op, (Object) e2, (Object) e1);
        }

        @Override
        public String toString() {
            return "BinaryOp(" + Integer.toString(op) + "," + e2 + "," + e1 + ")";
        }
    }

    public static class PrimitiveCast extends StackEntry {

        private final StackEntry e;
        private final Type t;

        public PrimitiveCast(StackEntry e, Type t, AbstractInsnNode insn) {
            super(insn);
            this.e = e;
            this.t = t;
        }

        public StackEntry e() {
            return e;
        }

        public Type t() {
            return t;
        }

        @Override
        public Type getType() {
            return t;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof PrimitiveCast)) return false;
            PrimitiveCast o = (PrimitiveCast) other;
            return Objects.equals(e, o.e) && Objects.equals(t, o.t);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) e, (Object) t);
        }

        @Override
        public String toString() {
            return "PrimitiveCast(" + e + "," + t + ")";
        }
    }

    public static class ReturnAddress extends StackEntry {

        public ReturnAddress(AbstractInsnNode insn) {
            super(insn);
        }

        @Override
        public Type getType() {
            return Type.INT_TYPE;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof ReturnAddress)) return false;
            ReturnAddress o = (ReturnAddress) other;
            return true;
        }

        @Override
        public int hashCode() {
            return Objects.hash();
        }

        @Override
        public String toString() {
            return "ReturnAddress(" + "" + ")";
        }
    }

    public static class GetField extends StackEntry {

        private final StackEntry obj;
        private final FieldInsnNode field;

        public GetField(StackEntry obj, FieldInsnNode field, AbstractInsnNode insn) {
            super(insn);
            this.obj = obj;
            this.field = field;
        }

        public StackEntry obj() {
            return obj;
        }

        public FieldInsnNode field() {
            return field;
        }

        @Override
        public Type getType() {
            return Type.getType(field.desc);
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof GetField)) return false;
            GetField o = (GetField) other;
            return Objects.equals(obj, o.obj) && Objects.equals(field, o.field);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) obj, (Object) field);
        }

        @Override
        public String toString() {
            return "GetField(" + obj + "," + field + ")";
        }
    }

    public static class Invoke extends StackEntry {

        private final int op;
        private final StackEntry[] params;
        private final StackEntry obj;
        private final MethodInsnNode method;

        public Invoke(int op, StackEntry[] params, StackEntry obj, MethodInsnNode method, AbstractInsnNode insn) {
            super(insn);
            this.op = op;
            this.params = params;
            this.obj = obj;
            this.method = method;
        }

        public int op() {
            return op;
        }

        public StackEntry[] params() {
            return params;
        }

        public StackEntry obj() {
            return obj;
        }

        public MethodInsnNode method() {
            return method;
        }

        @Override
        public Type getType() {
            return Type.getMethodType(method.desc).getReturnType();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Invoke)) return false;
            Invoke o = (Invoke) other;
            return op == o.op && Objects.equals(params, o.params)
                    && Objects.equals(obj, o.obj)
                    && Objects.equals(method, o.method);
        }

        @Override
        public int hashCode() {
            return Objects.hash(op, (Object) params, (Object) obj, (Object) method);
        }

        @Override
        public String toString() {
            return "Invoke(" + Integer.toString(op) + "," + params + "," + obj + "," + method + ")";
        }
    }

    public static class New extends StackEntry {

        private final Type t;

        public New(Type t, AbstractInsnNode insn) {
            super(insn);
            this.t = t;
        }

        public Type t() {
            return t;
        }

        @Override
        public Type getType() {
            return t;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof New)) return false;
            New o = (New) other;
            return Objects.equals(t, o.t);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) t);
        }

        @Override
        public String toString() {
            return "New(" + t + ")";
        }
    }

    public static class NewArray extends StackEntry {

        private final StackEntry len;
        private final Type t;

        public NewArray(StackEntry len, Type t, AbstractInsnNode insn) {
            super(insn);
            this.len = len;
            this.t = t;
        }

        public StackEntry len() {
            return len;
        }

        public Type t() {
            return t;
        }

        @Override
        public Type getType() {
            return t;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof NewArray)) return false;
            NewArray o = (NewArray) other;
            return Objects.equals(len, o.len) && Objects.equals(t, o.t);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) len, (Object) t);
        }

        @Override
        public String toString() {
            return "NewArray(" + len + "," + t + ")";
        }
    }

    public static class ArrayLength extends StackEntry {

        private final StackEntry array;

        public ArrayLength(StackEntry array, AbstractInsnNode insn) {
            super(insn);
            this.array = array;
        }

        public StackEntry array() {
            return array;
        }

        @Override
        public Type getType() {
            return Type.INT_TYPE;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof ArrayLength)) return false;
            ArrayLength o = (ArrayLength) other;
            return Objects.equals(array, o.array);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) array);
        }

        @Override
        public String toString() {
            return "ArrayLength(" + array + ")";
        }
    }

    public static class ArrayLoad extends StackEntry {

        private final StackEntry index;
        private final StackEntry e;

        public ArrayLoad(StackEntry index, StackEntry e, AbstractInsnNode insn) {
            super(insn);
            this.index = index;
            this.e = e;
        }

        public StackEntry index() {
            return index;
        }

        public StackEntry e() {
            return e;
        }

        @Override
        public Type getType() {
            return e.getType().getElementType();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof ArrayLoad)) return false;
            ArrayLoad o = (ArrayLoad) other;
            return Objects.equals(index, o.index) && Objects.equals(e, o.e);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) index, (Object) e);
        }

        @Override
        public String toString() {
            return "ArrayLoad(" + index + "," + e + ")";
        }
    }

    public static class Cast extends StackEntry {

        private final StackEntry obj;
        private final Type t;

        public Cast(StackEntry obj, Type t, AbstractInsnNode insn) {
            super(insn);
            this.obj = obj;
            this.t = t;
        }

        public StackEntry obj() {
            return obj;
        }

        public Type t() {
            return t;
        }

        @Override
        public Type getType() {
            return t;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Cast)) return false;
            Cast o = (Cast) other;
            return Objects.equals(obj, o.obj) && Objects.equals(t, o.t);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) obj, (Object) t);
        }

        @Override
        public String toString() {
            return "Cast(" + obj + "," + t + ")";
        }
    }

    public static class NewMultiArray extends StackEntry {

        private final StackEntry[] sizes;
        private final Type t;

        public NewMultiArray(StackEntry[] sizes, Type t, AbstractInsnNode insn) {
            super(insn);
            this.sizes = sizes;
            this.t = t;
        }

        public StackEntry[] sizes() {
            return sizes;
        }

        public Type t() {
            return t;
        }

        @Override
        public Type getType() {
            return t;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof NewMultiArray)) return false;
            NewMultiArray o = (NewMultiArray) other;
            return Objects.equals(sizes, o.sizes) && Objects.equals(t, o.t);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) sizes, (Object) t);
        }

        @Override
        public String toString() {
            return "NewMultiArray(" + sizes + "," + t + ")";
        }
    }

    public static class CaughtException extends StackEntry {

        private final Type t;

        public CaughtException(Type t, AbstractInsnNode insn) {
            super(insn);
            this.t = t;
        }

        public Type t() {
            return t;
        }

        @Override
        public Type getType() {
            return t;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof CaughtException)) return false;
            CaughtException o = (CaughtException) other;
            return Objects.equals(t, o.t);
        }

        @Override
        public int hashCode() {
            return Objects.hash((Object) t);
        }

        @Override
        public String toString() {
            return "CaughtException(" + t + ")";
        }
    }

    private final Type owner;
    private final MethodNode m;
    private final ListBuffer<StackEntry> stack = new ListBuffer<>();
    private final ListBuffer<LocalEntry> locals = new ListBuffer<>();
    private final Map<LabelNode, TryCatchBlockNode> catchHandlers = new HashMap<>();

    public StackAnalyser(Type owner, MethodNode m) {
        this.owner = owner;
        this.m = m;
        StackAnalyserLogic.initialize(this, owner, m);
    }

    public Type owner() {
        return owner;
    }

    public MethodNode m() {
        return m;
    }

    public ListBuffer<StackEntry> stack() {
        return stack;
    }

    public ListBuffer<LocalEntry> locals() {
        return locals;
    }

    // Name kept from the Scala original, which characterization tests and overrides still use.
    public Map<LabelNode, TryCatchBlockNode> codechicken$multipart$asm$StackAnalyser$$catchHandlers() {
        return catchHandlers;
    }

    public void pushL(LocalEntry entry) {
        setL(locals.size(), entry);
    }

    public void setL(int i, LocalEntry entry) {
        StackAnalyserLogic.setL(this, i, entry);
    }

    public void push(StackEntry entry) {
        insert(0, entry);
    }

    public StackEntry _pop(int i) {
        return stack.remove(stack.size() - i - 1);
    }

    public int _pop$default$1() {
        return 0;
    }

    public StackEntry pop(int i) {
        return StackAnalyserLogic.pop(this, i);
    }

    public int pop$default$1() {
        return 0;
    }

    public StackEntry peek(int i) {
        return stack.apply(stack.size() - i - 1);
    }

    public int peek$default$1() {
        return 0;
    }

    public void insert(int i, StackEntry entry) {
        StackAnalyserLogic.insert(this, i, entry);
    }

    public StackEntry[] popArgs(String desc) {
        return StackAnalyserLogic.popArgs(this, desc);
    }

    public void visitInsn(AbstractInsnNode ainsn) {
        StackAnalyserLogic.visitInsn(this, ainsn);
    }
}
