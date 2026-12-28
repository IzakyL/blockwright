package dev.blockwright.agent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnippetMappingsTest {
    private record Message(String f_2_) {}

    @Test
    void recordAccessorsShareTheComponentId(@TempDir Path temp) throws Exception {
        SnippetMappings names = new SnippetMappings(Files.writeString(temp.resolve("names"), """
            dev/blockwright/agent/SnippetMappingsTest$Message f_2_ - content
            probe/mappings/Game f_1_ - ticks
            """));
        assertEquals("f_2_", names.reflect(Message.class, "content", "()Ljava/lang/String;"));
        assertEquals("content", names.reflect(Message.class, "content", "(I)Ljava/lang/String;"));
        assertEquals("ticks", names.reflect(probe.mappings.Game.class, "ticks", "()I"));
    }

    @Test
    void reflectionMapsDeclaredFieldsAndInheritedOverloads(@TempDir Path temp) throws Exception {
        class Child extends probe.mappings.Game {}
        SnippetMappings names = new SnippetMappings(Files.writeString(temp.resolve("names"), """
            probe/mappings/Game f_1_ - ticks
            probe/mappings/Game m_1_ (I)I advance
            """));
        assertEquals("f_1_", names.reflect(probe.mappings.Game.class, "ticks", "-"));
        assertEquals("m_1_", names.reflect(Child.class, "advance", "(I)I"));
        assertEquals("advance", names.reflect(Child.class, "advance", "()I"));
        assertEquals("ticks", names.reflect(Child.class, "ticks", "-"));
    }

    @Test
    void intermediaryMovesClassesNestedTypesAndDescriptorsAcrossPackages(@TempDir Path temp) throws Throwable {
        SnippetMappings names = new SnippetMappings(Files.writeString(temp.resolve("names"), """
            world/model/Clock probe/mappings/Game
            world/model/Clock$Operation probe/mappings/Game$Action
            world/model/Clock$Operation m_2_ (I)I apply
            world/model/Clock f_1_ - ticks
            world/model/Clock m_1_ (I)I advance
            world/model/Clock invoke (Lworld/model/Clock$Operation;)I perform
            world/model/Clock dispatch (Lworld/model/Clock;)I read
            """));
        assertEquals("dispatch", names.reflect(probe.mappings.Game.class, "read", "(Lprobe/mappings/Game;)I"));
        assertEquals("f_1_", names.reflect(probe.mappings.Game.class, "ticks", "-"));
        TaskCompiler compiler = new TaskCompiler(getClass().getClassLoader(), names);
        compiler.load("clock", Map.of("sample/Child.java", """
            package sample;
            public class Child extends world.model.Clock {
                @Override public int advance(int count) {
                    return super.advance(count) + 1;
                }
            }
            """));
        assertEquals("40/42/43", compiler.task("""
            import world.model.Clock;
            public class Task {
                public static Object run(dev.blockwright.api.Context ctx) {
                    var child = new sample.Child();
                    Clock.Operation action = child::advance;
                    return child.ticks + "/" + Clock.read(child) + "/" + Clock.perform(action);
                }
            }
            """).invoke(null));
    }

    @Test
    void compilesNamedModulesAndLinksTheirOverridesAndMethodReferencesInSrg(@TempDir Path temp) throws Throwable {
        Path table = Files.writeString(temp.resolve("names"), """
            probe/mappings/Game$Action m_2_ (I)I apply
            probe/mappings/Game f_1_ - ticks
            probe/mappings/Game m_1_ (I)I advance
            """);
        TaskCompiler compiler = new TaskCompiler(getClass().getClassLoader(), new SnippetMappings(table));
        compiler.load("first", Map.of("sample/Child.java", """
            package sample;
            public class Child extends probe.mappings.Game {
                @Override public int advance(int count) {
                    return super.advance(count) + 1;
                }
            }
            """));
        compiler.load("second", Map.of("sample/Calls.java", """
            package sample;
            public class Calls {
                public static int call(Child child) {
                    java.util.function.IntUnaryOperator fn = child::advance;
                    return probe.mappings.Game.invoke(fn::applyAsInt);
                }
            }
            """));
        assertEquals("40/42/43", compiler.task("""
            public class Task {
                public static Object run(dev.blockwright.api.Context ctx) {
                    var child = new sample.Child();
                    return child.ticks + "/" + probe.mappings.Game.dispatch(child) + "/" + sample.Calls.call(child);
                }
            }
            """).invoke(null));
    }
}
