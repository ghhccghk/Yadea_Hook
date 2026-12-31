package com.ghhccghk.yadeahook.hooks

import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class TargetMatchTest {
    class Candidate(@JvmField val marker: String) {
        fun load(value: Int) = value.toString()
        fun load(value: Boolean) = value.toString()
    }

    @Test
    fun checksDescriptorsModifiersAndFieldsBeforeExposingMembers() {
        val type = Candidate::class.java
        val method = MethodFingerprint("load", "(I)Ljava/lang/String;", Modifier.PUBLIC or Modifier.FINAL)
        val field = FieldFingerprint("marker", "Ljava/lang/String;", Modifier.PUBLIC or Modifier.FINAL)
        val fingerprint = ClassFingerprint(
            type.name, Any::class.java.name, type.modifiers and CLASS_MODIFIER_MASK,
            methods = listOf(method), fields = listOf(field),
        )
        assertTrue(fingerprint.verify(type) is ClassVerifyResult.Success)
        assertTrue(fingerprint.copy(methods = listOf(method.copy(descriptor = "(J)Ljava/lang/String;")))
            .verify(type) is ClassVerifyResult.Failure)
        assertTrue(fingerprint.copy(methods = listOf(method.copy(requiredModifiers = Modifier.PUBLIC)))
            .verify(type) is ClassVerifyResult.Failure)
        assertTrue(fingerprint.copy(fields = listOf(field.copy(name = "different")))
            .verify(type) is ClassVerifyResult.Failure)
    }

    @Test
    fun missingOrChangedMineTargetDoesNotExposeAnUnverifiedGroup() {
        val type = Candidate::class.java
        val fingerprint = ClassFingerprint(
            type.name, Any::class.java.name, type.modifiers and CLASS_MODIFIER_MASK,
            methods = listOf(MethodFingerprint("load", "(I)Ljava/lang/String;", Modifier.PRIVATE)),
        )
        val group = TargetGroup("mine-test", listOf(fingerprint))
        assertTrue(group.verify { null } is TargetGroupResult.Failure)
        assertTrue(group.verify { type } is TargetGroupResult.Failure)
    }
}
