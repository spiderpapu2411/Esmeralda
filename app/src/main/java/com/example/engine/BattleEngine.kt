package com.example.engine

import com.example.model.Creature
import com.example.model.ElementType
import com.example.model.MoveData
import com.example.model.PartyMember
import kotlin.math.roundToInt
import kotlin.random.Random

data class AttackOutcome(
    val damage: Int,
    val effectiveness: Float,
    val hit: Boolean,
    val message: String
)

object BattleEngine {

    fun typeMultiplier(attackType: ElementType, defenderType: ElementType): Float = when (attackType) {
        ElementType.GRASS -> when (defenderType) {
            ElementType.WATER, ElementType.ROCK -> 2.0f
            ElementType.FIRE, ElementType.GRASS -> 0.5f
            else -> 1.0f
        }
        ElementType.FIRE -> when (defenderType) {
            ElementType.GRASS -> 2.0f
            ElementType.WATER, ElementType.ROCK, ElementType.FIRE -> 0.5f
            else -> 1.0f
        }
        ElementType.WATER -> when (defenderType) {
            ElementType.FIRE, ElementType.ROCK -> 2.0f
            ElementType.WATER, ElementType.GRASS -> 0.5f
            else -> 1.0f
        }
        ElementType.ELECTRIC -> when (defenderType) {
            ElementType.WATER -> 2.0f
            ElementType.ROCK, ElementType.GRASS, ElementType.ELECTRIC -> 0.5f
            else -> 1.0f
        }
        ElementType.ROCK -> when (defenderType) {
            ElementType.FIRE, ElementType.ELECTRIC -> 2.0f
            ElementType.WATER, ElementType.GRASS -> 0.5f
            else -> 1.0f
        }
        ElementType.PSYCHIC -> when (defenderType) {
            ElementType.DARK -> 0.5f
            else -> 1.0f
        }
        ElementType.DARK -> when (defenderType) {
            ElementType.PSYCHIC -> 2.0f
            else -> 1.0f
        }
        ElementType.NORMAL -> 1.0f
    }

    fun calculateAttack(
        attacker: Creature,
        attackerLevel: Int,
        defender: Creature,
        defenderLevel: Int,
        move: MoveData,
        rng: Random = Random.Default
    ): AttackOutcome {
        val accuracyRoll = rng.nextInt(1, 101)
        if (accuracyRoll > move.accuracy) {
            return AttackOutcome(0, 1.0f, false, "¡El ataque falló!")
        }

        val atk = attacker.statAtLevel(attacker.attack, attackerLevel).toFloat()
        val def = defender.statAtLevel(defender.defense, defenderLevel).toFloat().coerceAtLeast(1f)
        val moveType = ElementType.fromKey(move.elementType)
        val defType = ElementType.fromKey(defender.elementType)
        val stab = if (move.elementType == attacker.elementType) 1.25f else 1.0f
        val eff = typeMultiplier(moveType, defType)
        val variance = rng.nextFloat() * 0.15f + 0.85f

        val rawDamage = ((((2f * attackerLevel / 5f + 2f) * move.power * (atk / def)) / 24f) + 2f) * stab * eff * variance
        val finalDamage = rawDamage.roundToInt().coerceAtLeast(1)

        val effText = when {
            eff >= 1.8f -> " ¡Es súper eficaz!"
            eff <= 0.6f -> " No es muy eficaz..."
            else -> ""
        }
        return AttackOutcome(
            damage = finalDamage,
            effectiveness = eff,
            hit = true,
            message = "¡${attacker.name} usó ${move.name}! (-$finalDamage PS)$effText"
        )
    }

    fun attemptCapture(currentHp: Int, maxHp: Int, rng: Random = Random.Default): Boolean {
        val ratio = (1f - (currentHp.toFloat() / maxHp.coerceAtLeast(1))).coerceIn(0.05f, 0.95f)
        val chance = 0.25f + ratio * 0.65f
        return rng.nextFloat() < chance
    }

    fun grantXp(member: PartyMember, creature: Creature, gainedXp: Int): Pair<PartyMember, Boolean> {
        var xp = member.xp + gainedXp
        var level = member.level
        var leveledUp = false
        var threshold = level * 20
        while (xp >= threshold && level < 100) {
            xp -= threshold
            level++
            leveledUp = true
            threshold = level * 20
        }
        val newMax = creature.maxHpAtLevel(level)
        val hpBonus = (newMax - member.maxHp).coerceAtLeast(0)
        return member.copy(
            level = level,
            xp = xp,
            maxHp = newMax,
            currentHp = (member.currentHp + hpBonus).coerceAtMost(newMax)
        ) to leveledUp
    }
}
