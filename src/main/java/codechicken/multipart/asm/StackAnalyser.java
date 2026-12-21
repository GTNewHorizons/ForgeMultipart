package codechicken.multipart.asm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;

/** Symbolic operand stack and locals of one method, driven instruction by instruction. */
public class StackAnalyser {

    /** Stack slots a value of this type takes: 2 for long and double, 0 for void, otherwise 1. */
    public static int width(Type t) {
        return t.getSize();
    }

    /** Same as {@link #width(Type)}, for a type descriptor. */
    public static int width(String s) {
        return width(Type.getType(s));
    }

    /** Total slots of several values. */
    public static int width(Type... types) {
        int sum = 0;
        for (Type type : types) sum += width(type);
        return sum;
    }

    /** A value on the operand stack, described by how it was made. */
    public abstract static class StackEntry {

        private final AbstractInsnNode insn;

        protected StackEntry(AbstractInsnNode insn) {
            this.insn = insn;
        }

        /** The instruction that pushed this value. */
        public AbstractInsnNode insn() {
            return insn;
        }

        public abstract Type getType();
    }

    /** The content of a local variable slot. */
    public abstract static class LocalEntry {

        public abstract Type getType();
    }

    /** The receiver, in local 0. */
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

    /** A method parameter, by its index in the descriptor. */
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

    /** A local assigned from the stack. */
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

    /** A constant, or null. */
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

    /** A value read from a local. */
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

    /** The result of an operation on one value. */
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

    /** The result of an operation on two values. {@code e1} was pushed first and {@code e2} was on top. */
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

    /** A primitive conversion. */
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

    /** The return address pushed by JSR. */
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

    /** A field read. {@code obj} is null for a static field. */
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

    /** The result of a method call. {@code obj} is null for a static call. */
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

    /** A new object, before or after its constructor call. */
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

    /** A new one-dimensional array. */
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

    /** The length of an array. */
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

    /** An array element. */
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

    /** A checked cast. */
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

    /** A new multidimensional array. */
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

    /** The exception at the start of a catch handler. */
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
    private final List<StackEntry> stack = new ArrayList<>();
    private final List<LocalEntry> locals = new ArrayList<>();
    private final Map<LabelNode, TryCatchBlockNode> catchHandlers = new HashMap<>();

    /** Starts at the method's entry, with the receiver and parameters in the locals and an empty stack. */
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

    /** The live stack, bottom first. Long and double values appear twice. */
    public List<StackEntry> stack() {
        return stack;
    }

    /** The live locals, by slot. Long and double values appear twice, and unused slots are null. */
    public List<LocalEntry> locals() {
        return locals;
    }

    /** The method's try/catch blocks, by handler label. */
    public Map<LabelNode, TryCatchBlockNode> catchHandlers() {
        return catchHandlers;
    }

    /** Adds a local after the last slot. */
    public void pushL(LocalEntry entry) {
        setL(locals.size(), entry);
    }

    /** Sets the local at slot i, and the next slot for a long or double. */
    public void setL(int i, LocalEntry entry) {
        StackAnalyserLogic.setL(this, i, entry);
    }

    /** Pushes a value. A void entry is ignored. */
    public void push(StackEntry entry) {
        insert(0, entry);
    }

    /** Removes the single slot i places from the top. */
    public StackEntry _pop(int i) {
        return stack.remove(stack.size() - i - 1);
    }

    /** Removes the value i slots from the top, with both slots of a long or double. */
    public StackEntry pop(int i) {
        return StackAnalyserLogic.pop(this, i);
    }

    /** The entry i slots from the top. */
    public StackEntry peek(int i) {
        return stack.get(stack.size() - i - 1);
    }

    public StackEntry pop() {
        return pop(0);
    }

    public StackEntry peek() {
        return peek(0);
    }

    /** Inserts a value i slots from the top. */
    public void insert(int i, StackEntry entry) {
        StackAnalyserLogic.insert(this, i, entry);
    }

    /** Pops the arguments of a call with this method descriptor, and returns them in declaration order. */
    public StackEntry[] popArgs(String desc) {
        return StackAnalyserLogic.popArgs(this, desc);
    }

    /** Applies one instruction to the stack and locals. Visit the method's instructions in order. */
    public void visitInsn(AbstractInsnNode ainsn) {
        StackAnalyserLogic.visitInsn(this, ainsn);
    }
}
