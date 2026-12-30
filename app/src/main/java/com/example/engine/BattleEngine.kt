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
        ElementType.NORMAL -> when (defenderType) {
            ElementType.ROCK, ElementType.STEEL -> 0.5f
            ElementType.GHOST -> 0f
            else -> 1f
        }
        ElementType.FIRE -> when (defenderType) {
            ElementType.GRASS, ElementType.ICE, ElementType.BUG, ElementType.STEEL -> 2f
            ElementType.FIRE, ElementType.WATER, ElementType.ROCK, ElementType.DRAGON -> 0.5f
            else -> 1f
        }
        ElementType.WATER -> when (defenderType) {
            ElementType.FIRE, ElementType.GROUND, ElementType.ROCK -> 2f
            ElementType.WATER, ElementType.GRASS, ElementType.DRAGON -> 0.5f
            else -> 1f
        }
        ElementType.GRASS -> when (defenderType) {
            ElementType.WATER, ElementType.GROUND, ElementType.ROCK -> 2f
            ElementType.FIRE, ElementType.GRASS, ElementType.POISON, ElementType.FLYING, ElementType.BUG, ElementType.DRAGON, ElementType.STEEL -> 0.5f
            else -> 1f
        }
        ElementType.ELECTRIC -> when (defenderType) {
            ElementType.WATER, ElementType.FLYING -> 2f
            ElementType.ELECTRIC, ElementType.GRASS, ElementType.DRAGON -> 0.5f
            ElementType.GROUND -> 0f
            else -> 1f
        }
        ElementType.ICE -> when (defenderType) {
            ElementType.GRASS, ElementType.GROUND, ElementType.FLYING, ElementType.DRAGON -> 2f
            ElementType.FIRE, ElementType.WATER, ElementType.ICE, ElementType.STEEL -> 0.5f
            else -> 1f
        }
        ElementType.FIGHTING -> when (defenderType) {
            ElementType.NORMAL, ElementType.ICE, ElementType.ROCK, ElementType.DARK, ElementType.STEEL -> 2f
            ElementType.POISON, ElementType.FLYING, ElementType.PSYCHIC, ElementType.BUG, ElementType.FAIRY -> 0.5f
            ElementType.GHOST -> 0f
            else -> 1f
        }
        ElementType.POISON -> when (defenderType) {
            ElementType.GRASS, ElementType.FAIRY -> 2f
            ElementType.POISON, ElementType.GROUND, ElementType.ROCK, ElementType.GHOST -> 0.5f
            ElementType.STEEL -> 0f
            else -> 1f
        }
        ElementType.GROUND -> when (defenderType) {
            ElementType.FIRE, ElementType.ELECTRIC, ElementType.POISON, ElementType.ROCK, ElementType.STEEL -> 2f
            ElementType.GRASS, ElementType.BUG -> 0.5f
            ElementType.FLYING -> 0f
            else -> 1f
        }
        ElementType.FLYING -> when (defenderType) {
            ElementType.GRASS, ElementType.FIGHTING, ElementType.BUG -> 2f
            ElementType.ELECTRIC, ElementType.ROCK, ElementType.STEEL -> 0.5f
            else -> 1f
        }
        ElementType.PSYCHIC -> when (defenderType) {
            ElementType.FIGHTING, ElementType.POISON -> 2f
            ElementType.PSYCHIC, ElementType.STEEL -> 0.5f
            ElementType.DARK -> 0f
            else -> 1f
        }
        ElementType.BUG -> when (defenderType) {
            ElementType.GRASS, ElementType.PSYCHIC, ElementType.DARK -> 2f
            ElementType.FIRE, ElementType.FIGHTING, ElementType.POISON, ElementType.FLYING, ElementType.GHOST, ElementType.STEEL, ElementType.FAIRY -> 0.5f
            else -> 1f
        }
        ElementType.ROCK -> when (defenderType) {
            ElementType.FIRE, ElementType.ICE, ElementType.FLYING, ElementType.BUG -> 2f
            ElementType.FIGHTING, ElementType.GROUND, ElementType.STEEL -> 0.5f
            else -> 1f
        }
        ElementType.GHOST -> when (defenderType) {
            ElementType.PSYCHIC, ElementType.GHOST -> 2f
            ElementType.DARK -> 0.5f
            ElementType.NORMAL -> 0f
            else -> 1f
        }
        ElementType.DRAGON -> when (defenderType) {
            ElementType.DRAGON -> 2f
            ElementType.STEEL -> 0.5f
            ElementType.FAIRY -> 0f
            else -> 1f
        }
        ElementType.DARK -> when (defenderType) {
            ElementType.PSYCHIC, ElementType.GHOST -> 2f
            ElementType.FIGHTING, ElementType.DARK, ElementType.FAIRY -> 0.5f
            else -> 1f
        }
        ElementType.STEEL -> when (defenderType) {
            ElementType.ICE, ElementType.ROCK, ElementType.FAIRY -> 2f
            ElementType.FIRE, ElementType.WATER, ElementType.ELECTRIC, ElementType.STEEL -> 0.5f
            else -> 1f
        }
        ElementType.FAIRY -> when (defenderType) {
            ElementType.FIGHTING, ElementType.DRAGON, ElementType.DARK -> 2f
            ElementType.FIRE, ElementType.POISON, ElementType.STEEL -> 0.5f
            else -> 1f
        }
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

        val moveType = ElementType.fromKey(move.elementType)
        val defType = ElementType.fromKey(defender.elementType)
        val eff = typeMultiplier(moveType, defType)
        if (eff == 0f) {
            return AttackOutcome(
                damage = 0,
                effectiveness = 0f,
                hit = true,
                message = "¡No afecta a ${defender.name}!"
            )
        }

        val atk = attacker.statAtLevel(attacker.attack, attackerLevel).toFloat()
        val def = defender.statAtLevel(defender.defense, defenderLevel).toFloat().coerceAtLeast(1f)
        val stab = if (move.elementType == attacker.elementType) 1.25f else 1.0f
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
