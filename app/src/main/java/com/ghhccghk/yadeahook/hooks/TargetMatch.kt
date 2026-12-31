package com.ghhccghk.yadeahook.hooks

import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/**
 * JVM 描述符工具，用于把反射签名与脱壳 dump 中记录的描述符做精确比较。
 */
internal object JvmDescriptors {
    fun of(type: Class<*>): String = when {
        type == Void.TYPE -> "V"
        type == Boolean::class.javaPrimitiveType -> "Z"
        type == Byte::class.javaPrimitiveType -> "B"
        type == Char::class.javaPrimitiveType -> "C"
        type == Short::class.javaPrimitiveType -> "S"
        type == Int::class.javaPrimitiveType -> "I"
        type == Long::class.javaPrimitiveType -> "J"
        type == Float::class.javaPrimitiveType -> "F"
        type == Double::class.javaPrimitiveType -> "D"
        type.isArray -> "[" + (type.componentType?.let(::of) ?: "Ljava/lang/Object;")
        else -> "L" + type.name.replace('.', '/') + ";"
    }

    fun of(method: Method): String = buildString {
        append('(')
        method.parameterTypes.forEach { append(of(it)) }
        append(')')
        append(of(method.returnType))
    }

    fun of(constructor: Constructor<*>): String = buildString {
        append('(')
        constructor.parameterTypes.forEach { append(of(it)) }
        append(')')
        append('V')
    }

    fun of(field: Field): String = of(field.type)
}

/**
 * dexdump 的 access flags 额外包含 DEX 专属位（CONSTRUCTOR/DECLARED_SYNCHRONIZED），
 * 反射 API 不暴露这些位，比较前统一屏蔽。
 */
internal const val METHOD_MODIFIER_MASK: Int =
    Modifier.PUBLIC or Modifier.PRIVATE or Modifier.PROTECTED or Modifier.STATIC or
        Modifier.FINAL or Modifier.ABSTRACT or Modifier.NATIVE or Modifier.SYNCHRONIZED or
        0x40 /* BRIDGE */ or 0x80 /* VARARGS */ or Modifier.STRICT or 0x1000 /* SYNTHETIC */

internal const val FIELD_MODIFIER_MASK: Int =
    Modifier.PUBLIC or Modifier.PRIVATE or Modifier.PROTECTED or Modifier.STATIC or
        Modifier.FINAL or Modifier.VOLATILE or Modifier.TRANSIENT or 0x1000 /* SYNTHETIC */ or
        0x4000 /* ENUM */

internal const val CLASS_MODIFIER_MASK: Int =
    Modifier.PUBLIC or Modifier.PROTECTED or Modifier.PRIVATE or Modifier.ABSTRACT or
        Modifier.FINAL or Modifier.INTERFACE or Modifier.STATIC or 0x1000 /* SYNTHETIC */ or
        0x2000 /* ANNOTATION */ or 0x4000 /* ENUM */

/** 精确方法指纹：名称 + JVM 描述符 + 指定修饰符必须全部一致。 */
data class MethodFingerprint(
    val name: String,
    val descriptor: String,
    val requiredModifiers: Int = 0,
) {
    fun matches(method: Method): Boolean {
        if (method.name != name) return false
        if (JvmDescriptors.of(method) != descriptor) return false
        if ((method.modifiers and METHOD_MODIFIER_MASK) != (requiredModifiers and METHOD_MODIFIER_MASK)) return false
        return true
    }

    fun describe(): String = "$name$descriptor"
}

/** 精确构造器指纹。 */
data class ConstructorFingerprint(
    val descriptor: String,
    val requiredModifiers: Int = 0,
) {
    fun matches(constructor: Constructor<*>): Boolean {
        if (JvmDescriptors.of(constructor) != descriptor) return false
        if ((constructor.modifiers and METHOD_MODIFIER_MASK) != (requiredModifiers and METHOD_MODIFIER_MASK)) return false
        return true
    }
}

/** 精确字段指纹：名称 + JVM 类型描述符 + 指定修饰符必须全部一致。 */
data class FieldFingerprint(
    val name: String,
    val descriptor: String,
    val requiredModifiers: Int = 0,
) {
    fun matches(field: Field): Boolean {
        if (field.name != name) return false
        if (JvmDescriptors.of(field) != descriptor) return false
        if ((field.modifiers and FIELD_MODIFIER_MASK) != (requiredModifiers and FIELD_MODIFIER_MASK)) return false
        return true
    }

    fun describe(): String = "$name:$descriptor"
}

/**
 * 一个宿主类的完整指纹。类名、父类、类修饰符、接口列表、所有声明的目标方法/字段必须全部命中，
 * 且每个指纹必须恰好对应一个声明成员，避免混淆后同名不同签名的误匹配。
 *
 * [strictMembers] 为 true 时，实际声明的方法/字段数量必须与指纹数量完全一致；
 * 大混淆类（成员过多）可保持 false，但列出的每个目标成员仍然要求存在且唯一。
 */
data class ClassFingerprint(
    val name: String,
    val superName: String?,
    val modifiers: Int,
    val interfaces: List<String> = emptyList(),
    val methods: List<MethodFingerprint> = emptyList(),
    val constructors: List<ConstructorFingerprint> = emptyList(),
    val fields: List<FieldFingerprint> = emptyList(),
    val strictMembers: Boolean = false,
) {
    internal fun verify(clazz: Class<*>): ClassVerifyResult {
        if (clazz.name != name) {
            return ClassVerifyResult.Failure("类名不匹配: 期望 $name 实际 ${clazz.name}")
        }
        val actualSuper = clazz.superclass?.name
        if (actualSuper != superName) {
            return ClassVerifyResult.Failure("父类不匹配: 期望 $superName 实际 $actualSuper")
        }
        val actualModifiers = clazz.modifiers and CLASS_MODIFIER_MASK
        if (actualModifiers != modifiers) {
            return ClassVerifyResult.Failure(
                "类修饰符不匹配: 期望 ${Modifier.toString(modifiers)} 实际 ${Modifier.toString(actualModifiers)}"
            )
        }
        val actualInterfaces = clazz.interfaces.map { it.name }.toSet()
        val expectedInterfaces = interfaces.toSet()
        if (actualInterfaces != expectedInterfaces) {
            return ClassVerifyResult.Failure(
                "接口列表不匹配: 期望 $expectedInterfaces 实际 $actualInterfaces"
            )
        }

        val duplicateMethod = firstDuplicate(methods) { "${it.name}${it.descriptor}" }
        if (duplicateMethod != null) {
            return ClassVerifyResult.Failure("存在重复的方法指纹: $duplicateMethod")
        }
        val duplicateField = firstDuplicate(fields) { "${it.name}:${it.descriptor}" }
        if (duplicateField != null) {
            return ClassVerifyResult.Failure("存在重复的字段指纹: $duplicateField")
        }
        val duplicateConstructor = firstDuplicate(constructors) { it.descriptor }
        if (duplicateConstructor != null) {
            return ClassVerifyResult.Failure("存在重复的构造器指纹: $duplicateConstructor")
        }

        val declaredMethods = clazz.declaredMethods
        val declaredConstructors = clazz.declaredConstructors
        val declaredFields = clazz.declaredFields

        if (strictMembers) {
            if (declaredMethods.size != methods.size) {
                return ClassVerifyResult.Failure(
                    "声明方法数量不匹配: 期望 ${methods.size} 实际 ${declaredMethods.size}"
                )
            }
            if (declaredConstructors.size != constructors.size) {
                return ClassVerifyResult.Failure(
                    "声明构造器数量不匹配: 期望 ${constructors.size} 实际 ${declaredConstructors.size}"
                )
            }
            if (declaredFields.size != fields.size) {
                return ClassVerifyResult.Failure(
                    "声明字段数量不匹配: 期望 ${fields.size} 实际 ${declaredFields.size}"
                )
            }
        }

        val verifiedMethods = LinkedHashMap<String, Method>()
        for (fingerprint in methods) {
            val matched = declaredMethods.filter { fingerprint.matches(it) }
            if (matched.size != 1) {
                return ClassVerifyResult.Failure(
                    "方法指纹 ${fingerprint.describe()} 命中 ${matched.size} 个声明方法（需要恰好 1 个）"
                )
            }
            verifiedMethods["${fingerprint.name}${fingerprint.descriptor}"] = matched.single()
        }

        for (fingerprint in constructors) {
            val matched = declaredConstructors.filter { fingerprint.matches(it) }
            if (matched.size != 1) {
                return ClassVerifyResult.Failure(
                    "构造器指纹 ${fingerprint.descriptor} 命中 ${matched.size} 个声明构造器（需要恰好 1 个）"
                )
            }
        }

        val verifiedFields = LinkedHashMap<String, Field>()
        for (fingerprint in fields) {
            val matched = declaredFields.filter { fingerprint.matches(it) }
            if (matched.size != 1) {
                return ClassVerifyResult.Failure(
                    "字段指纹 ${fingerprint.name}:${fingerprint.descriptor} 命中 ${matched.size} 个声明字段（需要恰好 1 个）"
                )
            }
            verifiedFields["${fingerprint.name}:${fingerprint.descriptor}"] = matched.single()
        }

        return ClassVerifyResult.Success(VerifiedClass(clazz, verifiedMethods, verifiedFields))
    }

    private fun <T> firstDuplicate(items: List<T>, key: (T) -> String): String? {
        val seen = HashSet<String>()
        for (item in items) {
            val value = key(item)
            if (!seen.add(value)) return value
        }
        return null
    }
}

internal sealed interface ClassVerifyResult {
    data class Success(val verified: VerifiedClass) : ClassVerifyResult
    data class Failure(val reason: String) : ClassVerifyResult
}

/** 通过指纹校验的宿主类，只暴露校验通过的方法与字段。 */
class VerifiedClass internal constructor(
    val clazz: Class<*>,
    private val methods: Map<String, Method>,
    private val fields: Map<String, Field>,
) {
    fun method(name: String, descriptor: String): Method =
        methods["$name$descriptor"] ?: error("未通过指纹校验的方法: ${clazz.name}#$name$descriptor")

    fun field(name: String, descriptor: String): Field =
        fields["$name:$descriptor"] ?: error("未通过指纹校验的字段: ${clazz.name}#$name:$descriptor")

    internal fun readableField(name: String, descriptor: String): Field =
        field(name, descriptor).apply { isAccessible = true }
}

/**
 * 一个 Hook 目标组。组内所有类必须全部通过指纹校验，任一项失败整组不安装。
 */
data class TargetGroup(
    val name: String,
    val classes: List<ClassFingerprint>,
) {
    internal fun verify(loader: (String) -> Class<*>?): TargetGroupResult {
        val verified = LinkedHashMap<String, VerifiedClass>()
        for (fingerprint in classes) {
            try {
                val clazz = loader(fingerprint.name)
                    ?: return TargetGroupResult.Failure("${fingerprint.name} 未找到")
                when (val result = fingerprint.verify(clazz)) {
                    is ClassVerifyResult.Failure ->
                        return TargetGroupResult.Failure("${fingerprint.name}: ${result.reason}")
                    is ClassVerifyResult.Success ->
                        verified[fingerprint.name] = result.verified
                }
            } catch (cause: Throwable) {
                return TargetGroupResult.Failure(
                    "${fingerprint.name} 校验异常: ${cause.javaClass.name}: ${cause.message}"
                )
            }
        }
        return TargetGroupResult.Success(verified)
    }
}

internal sealed interface TargetGroupResult {
    data class Success(val classes: Map<String, VerifiedClass>) : TargetGroupResult
    data class Failure(val reason: String) : TargetGroupResult
}

internal fun TargetGroupResult.Success.require(name: String): VerifiedClass =
    classes[name] ?: error("目标组缺少已校验的类: $name")
