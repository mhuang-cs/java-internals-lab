package com.demo.spring.init;

/**
 * 对比实验 1：纯 Java 类的初始化顺序、构造器调用关系与普通/继承/接口方法执行规则
 *
 * 核心结论：
 * 1. 类加载阶段（整个 JVM 周期只执行一次）：父类静态变量/静态块 -> 子类静态变量/静态块
 * 2. 对象创建阶段（每次 new 都执行）：父类实例变量/实例块 -> 父类构造器 -> 子类实例变量/实例块 -> 子类构造器
 * 3. 有参构造 vs 无参构造：没有固定优先级，new 时调用哪个就执行哪个（除非内部用 this(...) 显式互调）
 * 4. 普通方法 / 继承重写方法 / 接口实现方法：不会自动执行，只有被代码显式调用时才运行
 */
public class JavaObjectInitOrderDemo {

    public static void main(String[] args) {
        System.out.println("====== 实验 A：第一次 new Child()（触发类加载 + 无参构造通过 this() 委托给有参构造）======");
        Child child1 = new Child();

        System.out.println("\n====== 实验 B：显式调用普通方法、继承方法、接口方法（不调用永远不执行）======");
        child1.interfaceMethod();   // 实现接口的方法
        child1.defaultMethod();     // 接口 default 方法
        child1.overrideMethod();    // 重写父类的方法（多态：走子类实现）
        child1.parentOnlyMethod();  // 继承自父类的普通方法
        child1.childNormalMethod(); // 子类自己的普通方法

        System.out.println("\n====== 实验 C：第二次 new Child(\"直连有参\")（静态块不再执行，且无参构造不执行）======");
        Child child2 = new Child("直连有参");
        child2.overrideMethod();
    }

    interface Workable {
        void interfaceMethod();

        default void defaultMethod() {
            System.out.println("[接口 default 方法] Workable.defaultMethod() 被调用");
        }
    }

    static class Parent {
        // 1. 父类静态变量与静态代码块：按代码编写顺序执行
        private static final String PARENT_STATIC = init("[1. 父类 - 静态变量]");

        static {
            System.out.println("[2. 父类 - 静态代码块]");
        }

        // 5. 父类实例变量与实例代码块：每次 new 都会在父类构造器之前执行
        private final String parentField = init("[5. 父类 - 实例变量]");

        {
            System.out.println("[6. 父类 - 实例代码块]");
        }

        public Parent() {
            System.out.println("[7. 父类 - 无参构造] Parent()");
        }

        public Parent(String name) {
            System.out.println("[7. 父类 - 有参构造] Parent(String) -> " + name);
        }

        public void parentOnlyMethod() {
            System.out.println("[继承的普通方法] Parent.parentOnlyMethod() 被调用");
        }

        public void overrideMethod() {
            System.out.println("[父类方法] Parent.overrideMethod()");
        }

        protected static String init(String label) {
            System.out.println(label);
            return label;
        }
    }

    static class Child extends Parent implements Workable {
        // 3. 子类静态变量与静态代码块
        private static final String CHILD_STATIC = init("[3. 子类 - 静态变量]");

        static {
            System.out.println("[4. 子类 - 静态代码块]");
        }

        // 8. 子类实例变量与实例代码块：在父类构造器执行完之后、子类构造器执行体之前运行
        private final String childField = init("[8. 子类 - 实例变量]");

        {
            System.out.println("[9. 子类 - 实例代码块]");
        }

        public Child() {
            // 通过 this(...) 显式委托给本类有参构造；如果不写这行，编译器默认插入 super() 调用父类无参构造
            this("来自无参构造的默认参数");
            System.out.println("[10-B. 子类 - 无参构造] Child() 执行体结束");
        }

        public Child(String name) {
            // 显式指定调用父类有参构造（必须位于第一行）
            super(name);
            System.out.println("[10-A. 子类 - 有参构造] Child(String) 执行体结束 -> " + name);
        }

        @Override
        public void interfaceMethod() {
            System.out.println("[接口实现方法] Child.interfaceMethod() 被调用");
        }

        @Override
        public void overrideMethod() {
            System.out.println("[重写父类方法] Child.overrideMethod() 被调用（多态生效）");
        }

        public void childNormalMethod() {
            System.out.println("[子类普通方法] Child.childNormalMethod() 被调用");
        }
    }
}

