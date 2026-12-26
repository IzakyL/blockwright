package dev.blockwright.api;

import dev.blockwright.agent.SnippetMappings;

import java.lang.invoke.MethodType;
import java.lang.reflect.Member;

/** Use the same Minecraft names for reflection as for compiled tasks. Unmapped names pass through. */
public final class MemberNames {
    private MemberNames() {
    }

    /** Binary name accepted by Class.forName in this game. */
    public static String runtimeClass(String binaryName) {
        return SnippetMappings.runtimeClass(binaryName);
    }

    /** Binary name of a class in the source namespace. */
    public static String sourceClass(Class<?> type) {
        return SnippetMappings.sourceClass(type.getName());
    }

    /** Method descriptor suitable for MethodType.fromMethodDescriptorString. */
    public static String runtimeDescriptor(String descriptor) {
        return SnippetMappings.runtimeDescriptor(descriptor);
    }

    /** The source name of a reflected method or field, including mod overrides of game methods. */
    public static String source(Member member) {
        return SnippetMappings.sourceName(member.getName());
    }

    /** The field name for Class.getDeclaredField on its declaring class. */
    public static String field(Class<?> owner, String name) {
        return SnippetMappings.runtimeName(owner, name, "-");
    }

    /** The method name for a MethodHandles lookup, including inherited overloads. */
    public static String method(Class<?> owner, String name, MethodType signature) {
        return SnippetMappings.runtimeName(owner, name, signature.toMethodDescriptorString());
    }
}
