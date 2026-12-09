#!/usr/bin/env python3
"""
Translate the 1.21.1 Yarn sources into 26.2 Mojang names.

26.2 keeps most of the class *names* the Yarn tree uses - Identifier, Level, Player,
Vec3, DataComponents, ItemStack - but moves them under Mojang packages. So this is
mostly an import rewrite plus a rename table, not a redesign.

Anything this script cannot translate is left alone and surfaces as a javac error on
the next CI run; that is deliberate, because a wrong guess here produces code that
compiles and then misbehaves in game.
"""
import os
import re
import sys

ROOT = 'build-26.2/src/main/java/endiq/turtleoptimizer'

# ---------------------------------------------------------------- imports
IMPORTS = {
    # world / level
    'net.minecraft.world.World': 'net.minecraft.world.level.Level',
    'net.minecraft.client.world.ClientWorld': 'net.minecraft.client.multiplayer.ClientLevel',
    'net.minecraft.world.RaycastContext': 'net.minecraft.world.level.ClipContext',
    'net.minecraft.world.WorldEvents': 'net.minecraft.world.level.block.LevelEvent',
    # blocks
    'net.minecraft.block.Block': 'net.minecraft.world.level.block.Block',
    'net.minecraft.block.BlockState': 'net.minecraft.world.level.block.state.BlockState',
    'net.minecraft.nbt.NbtCompound': 'net.minecraft.nbt.CompoundTag',
    'net.minecraft.entity.data.DataTracker.Builder': 'net.minecraft.network.syncher.SynchedEntityData.Builder',
    'net.minecraft.util.math.Vec3i': 'net.minecraft.core.Vec3i',
    'net.minecraft.block.Blocks': 'net.minecraft.world.level.block.Blocks',
    'net.minecraft.block.BedBlock': 'net.minecraft.world.level.block.BedBlock',
    'net.minecraft.block.RespawnAnchorBlock': 'net.minecraft.world.level.block.RespawnAnchorBlock',
    'net.minecraft.block.enums.BedPart': 'net.minecraft.world.level.block.state.properties.BedPart',
    'net.minecraft.state.property.Properties': 'net.minecraft.world.level.block.state.properties.BlockStateProperties',
    # entity
    'net.minecraft.entity.Entity': 'net.minecraft.world.entity.Entity',
    'net.minecraft.entity.EntityType': 'net.minecraft.world.entity.EntityType',
    'net.minecraft.entity.EntityType.END_CRYSTAL': 'net.minecraft.world.entity.EntityType.END_CRYSTAL',
    'net.minecraft.entity.LivingEntity': 'net.minecraft.world.entity.LivingEntity',
    'net.minecraft.entity.player.PlayerEntity': 'net.minecraft.world.entity.player.Player',
    'net.minecraft.entity.decoration.EndCrystalEntity': 'net.minecraft.world.entity.boss.enderdragon.EndCrystal',
    'net.minecraft.entity.decoration.ItemFrameEntity': 'net.minecraft.world.entity.decoration.ItemFrame',
    'net.minecraft.entity.FlyingItemEntity': 'net.minecraft.world.entity.projectile.ItemSupplier',
    'net.minecraft.entity.projectile.ProjectileEntity': 'net.minecraft.world.entity.projectile.Projectile',
    'net.minecraft.entity.projectile.PersistentProjectileEntity': 'net.minecraft.world.entity.projectile.arrow.AbstractArrow',
    'net.minecraft.entity.projectile.ArrowEntity': 'net.minecraft.world.entity.projectile.arrow.Arrow',
    'net.minecraft.entity.projectile.TridentEntity': 'net.minecraft.world.entity.projectile.arrow.ThrownTrident',
    'net.minecraft.util.UseAction': 'net.minecraft.world.item.ItemUseAnimation',
    'net.minecraft.entity.projectile.FireworkRocketEntity': 'net.minecraft.world.entity.projectile.FireworkRocketEntity',
    'net.minecraft.entity.projectile.ProjectileUtil': 'net.minecraft.world.entity.projectile.ProjectileUtil',
    'net.minecraft.entity.projectile.thrown.ThrownEntity': 'net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile',
    'net.minecraft.entity.effect.StatusEffects': 'net.minecraft.world.effect.MobEffects',
    'net.minecraft.entity.EntityStatuses': 'net.minecraft.world.entity.EntityEvent',
    # client
    'net.minecraft.client.MinecraftClient': 'net.minecraft.client.Minecraft',
    'net.minecraft.client.network.ClientPlayerEntity': 'net.minecraft.client.player.LocalPlayer',
    'net.minecraft.client.network.ClientPlayNetworkHandler': 'net.minecraft.client.multiplayer.ClientPacketListener',
    'net.minecraft.client.network.ClientPlayerInteractionManager': 'net.minecraft.client.multiplayer.MultiPlayerGameMode',
    'net.minecraft.client.particle.ParticleEngine': 'net.minecraft.client.particle.ParticleEngine',
    'net.minecraft.client.particle.ParticleManager': 'net.minecraft.client.particle.ParticleEngine',
    'net.minecraft.client.particle.ParticleRenderType': 'net.minecraft.client.particle.ParticleRenderType',
    'net.minecraft.client.particle.ParticleTextureSheet': 'net.minecraft.client.particle.ParticleRenderType',
    'net.minecraft.client.particle.Particle': 'net.minecraft.client.particle.Particle',
    # particles
    'net.minecraft.particle.ParticleEffect': 'net.minecraft.core.particles.ParticleOptions',
    'net.minecraft.particle.ParticleType': 'net.minecraft.core.particles.ParticleType',
    'net.minecraft.particle.ParticleTypes': 'net.minecraft.core.particles.ParticleTypes',
    'net.minecraft.core.particles.ParticleOptions': 'net.minecraft.core.particles.ParticleOptions',
    'net.minecraft.core.particles.ParticleType': 'net.minecraft.core.particles.ParticleType',
    'net.minecraft.core.particles.ParticleTypes': 'net.minecraft.core.particles.ParticleTypes',
    # items
    'net.minecraft.item.ItemStack': 'net.minecraft.world.item.ItemStack',
    'net.minecraft.item.Item': 'net.minecraft.world.item.Item',
    'net.minecraft.item.Items': 'net.minecraft.world.item.Items',
    'net.minecraft.item.TridentItem': 'net.minecraft.world.item.TridentItem',
    'net.minecraft.item.CrossbowItem': 'net.minecraft.world.item.CrossbowItem',
    'net.minecraft.item.EndCrystalItem': 'net.minecraft.world.item.EndCrystalItem',
    'net.minecraft.item.ItemUsageContext': 'net.minecraft.world.item.context.UseOnContext',
    'net.minecraft.component.type.PotionContentsComponent': 'net.minecraft.world.item.alchemy.PotionContents',
    'net.minecraft.potion.Potions': 'net.minecraft.world.item.alchemy.Potions',
    # enchantment
    'net.minecraft.enchantment.EnchantmentHelper': 'net.minecraft.world.item.enchantment.EnchantmentHelper',
    'net.minecraft.enchantment.Enchantments': 'net.minecraft.world.item.enchantment.Enchantments',
    # util
    'net.minecraft.util.math.BlockPos': 'net.minecraft.core.BlockPos',
    'net.minecraft.util.math.Box': 'net.minecraft.world.phys.AABB',
    'net.minecraft.util.math.Direction': 'net.minecraft.core.Direction',
    'net.minecraft.util.math.MathHelper': 'net.minecraft.util.Mth',
    'net.minecraft.util.math.Vec3d': 'net.minecraft.world.phys.Vec3',
    'net.minecraft.util.math.random.Random': 'net.minecraft.util.RandomSource',
    'net.minecraft.util.Hand': 'net.minecraft.world.InteractionHand',
    'net.minecraft.util.UseAction': 'net.minecraft.world.item.ItemUseAnimation',
    'net.minecraft.util.ActionResult': 'net.minecraft.world.InteractionResult',
    'net.minecraft.util.hit.BlockHitResult': 'net.minecraft.world.phys.BlockHitResult',
    'net.minecraft.util.hit.EntityHitResult': 'net.minecraft.world.phys.EntityHitResult',
    'net.minecraft.util.hit.HitResult': 'net.minecraft.world.phys.HitResult',
    'net.minecraft.util.Identifier': 'net.minecraft.resources.Identifier',
    # sound
    'net.minecraft.sound.SoundCategory': 'net.minecraft.sounds.SoundSource',
    'net.minecraft.sound.SoundEvents': 'net.minecraft.sounds.SoundEvents',
    # packets
    'net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket': 'net.minecraft.network.protocol.game.ClientboundAddEntityPacket',
    'net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket': 'net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket',
    'net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket': 'net.minecraft.network.protocol.game.ClientboundEntityEventPacket',
    'net.minecraft.network.packet.s2c.play.ExplosionS2CPacket': 'net.minecraft.network.protocol.game.ClientboundExplodePacket',
    'net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket': 'net.minecraft.network.protocol.game.ClientboundSetHealthPacket',
    'net.minecraft.network.listener.ClientPlayPacketListener': 'net.minecraft.network.protocol.game.ClientGamePacketListener',
    'net.minecraft.network.packet.Packet': 'net.minecraft.network.protocol.Packet',
    'net.minecraft.server.network.EntityTrackerEntry': 'net.minecraft.server.level.ServerEntity',
    # components / registry
    'net.minecraft.component.DataComponentTypes': 'net.minecraft.core.component.DataComponents',
    'net.minecraft.registry.RegistryKeys': 'net.minecraft.core.registries.Registries',
    'net.minecraft.registry.DynamicRegistryManager': 'net.minecraft.core.RegistryAccess',
    'net.minecraft.registry.RegistryKey': 'net.minecraft.resources.ResourceKey',
    'net.minecraft.entity.data.DataTracker': 'net.minecraft.network.syncher.SynchedEntityData',
}

# ---------------------------------------------------------------- identifiers
RENAMES = [
    # type names
    (r'\bClientWorld\b', 'ClientLevel'),
    (r'\bWorld\b', 'Level'),
    (r'\bClientPlayerEntity\b', 'LocalPlayer'),
    (r'\bClientPlayNetworkHandler\b', 'ClientPacketListener'),
    (r'\bClientPlayerInteractionManager\b', 'MultiPlayerGameMode'),
    (r'\bMinecraftClient\b', 'Minecraft'),
    (r'\bPlayerEntity\b', 'Player'),
    (r'\bEndCrystalEntity\b', 'EndCrystal'),
    (r'\bItemFrameEntity\b', 'ItemFrame'),
    (r'\bPersistentProjectileEntity\b', 'AbstractArrow'),
    (r'\bArrowEntity\b', 'Arrow'),
    (r'\bTridentEntity\b', 'ThrownTrident'),
    (r'\bThrownEntity\b', 'ThrowableProjectile'),
    (r'\bProjectileEntity\b', 'Projectile'),
    (r'\bFlyingItemEntity\b', 'ItemSupplier'),
    (r'\bParticleManager\b', 'ParticleEngine'),
    (r'\bVec3d\b', 'Vec3'),
    (r'\bBox\b', 'AABB'),
    (r'\bMathHelper\b', 'Mth'),
    (r'\bNbtCompound\b', 'CompoundTag'),
    (r'\bRandom\b', 'RandomSource'),
    (r'\bParticleEffect\b', 'ParticleOptions'),
    (r'\bParticleTextureSheet\b', 'ParticleRenderType'),
    (r'\bItemUsageContext\b', 'UseOnContext'),
    (r'\bPotionContentsComponent\b', 'PotionContents'),
    (r'\bDataComponentTypes\b', 'DataComponents'),
    (r'\bActionHand\b', 'InteractionHand'),
    (r'\bHand\.MAIN_HAND\b', 'InteractionHand.MAIN_HAND'),
    (r'\bHand\.OFF_HAND\b', 'InteractionHand.OFF_HAND'),
    (r'\bHand\b', 'InteractionHand'),
    (r'\bUseAction\b', 'ItemUseAnimation'),
    (r'\bActionResult\b', 'InteractionResult'),
    (r'\bSoundCategory\b', 'SoundSource'),
    (r'\bEntityStatuses\b', 'EntityEvent'),
    (r'\bEntitySpawnS2CPacket\b', 'ClientboundAddEntityPacket'),
    (r'\bEntitiesDestroyS2CPacket\b', 'ClientboundRemoveEntitiesPacket'),
    (r'\bEntityStatusS2CPacket\b', 'ClientboundEntityEventPacket'),
    (r'\bExplosionS2CPacket\b', 'ClientboundExplodePacket'),
    (r'\bHealthUpdateS2CPacket\b', 'ClientboundSetHealthPacket'),
    (r'\bClientPlayPacketListener\b', 'ClientGamePacketListener'),
    (r'\bEntityTrackerEntry\b', 'ServerEntity'),
    (r'\bDataTracker\b', 'SynchedEntityData'),
    (r'\bRaycastContext\b', 'ClipContext'),
    (r'\bShapeContext\b', 'CollisionContext'),
    # members
    (r'\bisClient\b', 'isClientSide'),
    (r'\bgetEntityById\b', 'getEntity'),
    # isAir() exists in 26.2 - an early guess renamed it to isEmptyBlock(), which does not.
    (r'\bsetBlockState\b', 'setBlockAndUpdate'),
    (r'\bgetBlockState\b', 'getBlockState'),
    (r'\bsyncWorldEvent\b', 'levelEvent'),
    (r'\bgetPitch\(\)', 'getXRot()'),
    (r'\bgetYaw\(\)', 'getYRot()'),
    (r'\bsetPitch\(', 'setXRot('),
    (r'\bsetYaw\(', 'setYRot('),
    (r'\bprevPitch\b', 'xRotO'),
    (r'\bprevYaw\b', 'yRotO'),
    (r'\bgetPos\(\)', 'position()'),
    (r'\bsetVelocity\(', 'setDeltaMovement('),
    (r'\bgetVelocity\(\)', 'getDeltaMovement()'),
    (r'\bgetX\(\)', 'getX()'),
    (r'\bgetY\(\)', 'getY()'),
    (r'\bgetZ\(\)', 'getZ()'),
    (r'\bgetBoundingBox\(\)', 'getBoundingBox()'),
    (r'\bgetEyePos\(\)', 'getEyePosition()'),
    (r'\bgetCameraPosVec\b', 'getEyePosition'),
    (r'\bgetRotationVec\b', 'getViewVector'),
    (r'\bgetStack\(\)', 'getItem()'),
    (r'\bisSpectator\(\)', 'isSpectator()'),
    (r'\bcanHit\(\)', 'canHitEntity()'),
    (r'\bgetWorld\(\)', 'level()'),
    (r'\bgetEntityType\(\)', 'getType()'),
    (r'\bgetEntityId\(\)', 'getId()'),
    (r'\bgetMaxUseTime\(', 'getUseDuration('),
    (r'\bgetUseAction\(\)', 'getUseAnimation()'),
    (r'\bgetAbilities\(\)', 'getAbilities()'),
    (r'\bgetBlockInteractionRange\(\)', 'blockInteractionRange()'),
    (r'\bgetEntityInteractionRange\(\)', 'entityInteractionRange()'),
    (r'\bgetProjectileType\(', 'getProjectile('),
    (r'\bisEmpty\(\)', 'isEmpty()'),
    (r'\bgetItem\(\)\.isFood\b', 'getItem().isEdible'),
    (r'\bgetDefaultStack\(\)', 'getDefaultInstance()'),
    (r'\bgetMaxCount\(\)', 'getMaxStackSize()'),
    (r'\bconsumeClick\(\)', 'consumeClick()'),
    (r'\bclientWorld\b', 'clientLevel'),
    (r'\bclient\.world\b', 'client.level'),
    (r'\bgetInstance\(\)\.world\b', 'getInstance().level'),
    (r'net\.minecraft\.client\.world\.ClientLevel', 'net.minecraft.client.multiplayer.ClientLevel'),
    (r'\binteractionManager\b', 'gameMode'),
    (r'\bparticleManager\b', 'particleEngine'),
    (r'\bgetInstance\(\)', 'getInstance()'),
    (r'\bgetBiomeAccess\b', 'getBiomeManager'),
    (r'\brandom\b', 'random'),
    (r'\baddEntity\(', 'addEntity('),
    (r'\bgetBlockEntity\(', 'getBlockEntity('),
    (r'\bplaySound\(', 'playSound('),
    (r'\bspawnEntity\(', 'addFreshEntity('),
    (r'\bgetOtherEntities\(', 'getEntities('),
    (r'\bgetEntitiesByClass\(', 'getEntitiesOfClass('),
    (r'\bisRemoved\(\)', 'isRemoved()'),
    (r'\bdiscard\(\)', 'discard()'),
    (r'\bgetPos\(\)', 'position()'),
    (r'\bgetBottomY\(\)', 'getMinY()'),
    (r'\bgetTopY\(\)', 'getMaxY()'),
    (r'\bgetTime\(\)', 'getGameTime()'),

    # Accessor renames found by compiling, one CI run at a time. Recorded so a re-run lands on
    # the same names instead of rediscovering the whole error surface.
    (r'\.isInsideBlock\(\)', '.isInside()'),
    (r'\.getItemUseTimeLeft\(\)', '.getUseItemRemainingTicks()'),
    (r'\.getDefaultState\(\)', '.defaultBlockState()'),
    (r'\.toImmutable\(\)', '.immutable()'),
    (r'\.getSide\(\)', '.getDirection()'),
    (r'\.canHitEntity\(\)', '.isPickable()'),
    (r'\.stretch\(', '.expandTowards('),
    (r'\.expand\(', '.inflate('),

    # Deliberately no rule for local variable names or javadoc prose. A re-run may pick a
    # different name for a pattern variable; that compiles the same. Trying to pin it with a
    # regex is how you rename a variable in a file that had a good one already.
]

# Imports that only exist in Yarn and must simply be dropped/replaced by hand.
DROP_IMPORTS = {
    'net.minecraft.util.math.Vec3i',
}



# Fully-qualified package rewrites, applied after the identifier table.
FQ_RENAMES = [
    (r'net\.minecraft\.item\.([A-Z]\w*)', r'net.minecraft.world.item.\1'),
    (r'net\.minecraft\.entity\.data\.([A-Z]\w*)', r'net.minecraft.network.syncher.\1'),
    (r'net\.minecraft\.network\.packet\.s2c\.play\.([A-Z]\w*)',
     r'net.minecraft.network.protocol.game.\1'),
    (r'net\.minecraft\.network\.packet\.([A-Z]\w*)', r'net.minecraft.network.protocol.\1'),
    (r'net\.minecraft\.network\.listener\.([A-Z]\w*)',
     r'net.minecraft.network.protocol.game.\1'),
    (r'net\.minecraft\.server\.network\.([A-Z]\w*)', r'net.minecraft.server.level.\1'),
    (r'net\.minecraft\.block\.([A-Z]\w*)', r'net.minecraft.world.level.block.\1'),
    (r'net\.minecraft\.util\.math\.Mth', 'net.minecraft.util.Mth'),
    (r'net\.minecraft\.util\.math\.Vec3i', 'net.minecraft.core.Vec3i'),
    (r'net\.minecraft\.util\.math\.([A-Z]\w*)', r'net.minecraft.world.phys.\1'),
    (r'net\.minecraft\.util\.Hand', 'net.minecraft.world.InteractionHand'),
    (r'net\.minecraft\.util\.([A-Z]\w*)', r'net.minecraft.util.\1'),
    (r'net\.minecraft\.entity\.projectile\.arrow\.([A-Z]\w*)',
     r'net.minecraft.world.entity.projectile.arrow.\1'),
    (r'net\.minecraft\.entity\.projectile\.([A-Z]\w*)',
     r'net.minecraft.world.entity.projectile.\1'),
    (r'net\.minecraft\.entity\.([A-Z]\w*)', r'net.minecraft.world.entity.\1'),
    (r'net\.minecraft\.nbt\.([A-Z]\w*)', r'net.minecraft.nbt.\1'),
    (r'net\.minecraft\.world\.phys\.shapes\.CollisionContext',
     'net.minecraft.world.phys.shapes.CollisionContext'),
]

def rewrite_import(line):
    """Map a whole Yarn import path to its 26.2 path, or leave it alone."""
    m = re.match(r'import (?:static )?(net\.minecraft\.[\w.]+);', line)
    if not m:
        return line
    path = m.group(1)
    # exact table hit first
    if path in IMPORTS:
        return 'import %s;\n' % IMPORTS[path]
    # otherwise resolve the longest matching prefix, so sub-packages follow the parent
    for yarn in sorted(IMPORTS, key=lambda k: -len(k)):
        if path == yarn:
            return 'import %s;\n' % IMPORTS[yarn]
        if path.startswith(yarn + '.'):
            return 'import %s.%s;\n' % (IMPORTS[yarn], path[len(yarn) + 1:])
    return line


def translate(path):
    src = open(path, encoding='utf-8').read()
    orig = src

    # 1) imports: resolve whole paths. Doing renames first would corrupt package
    #    names, e.g. "net.minecraft.network.packet.s2c.play" contains "packet".
    out = []
    for line in src.splitlines(keepends=True):
        if line.lstrip().startswith('import net.minecraft.'):
            new = rewrite_import(line)
            if new is None:
                continue
            out.append(new)
        else:
            out.append(line)
    src = ''.join(out)

    # 2) drop Yarn-only imports
    for d in DROP_IMPORTS:
        src = src.replace('import %s;\n' % d, '')

    # 3) identifiers. \b keeps these off dotted paths because a dot is not a word
    #    character, so "net.minecraft.Level" cannot be produced from a package name.
    for pat, rep in RENAMES:
        src = re.sub(pat, rep, src)

    # 4) fully-qualified references with no import, e.g. "net.minecraft.item.ItemStack".
    #    Step 3 could not touch these: a dot is a word boundary, so no identifier
    #    pattern matches across a package path. Rewrite known package prefixes.
    for pat, rep in FQ_RENAMES:
        src = re.sub(pat, rep, src)

    if src != orig:
        open(path, 'w', encoding='utf-8').write(src)
        return True
    return False


# Files that are already written in 26.2 terms (no Minecraft API), or that were
# hand-written for 26.2 and would only be damaged by a mechanical pass.
NATIVE = {
    'OptimizerConfig.java', 'Aggression.java', 'OptimizerFeature.java',
    'TurtleOptimizer.java', 'OptimizerScreen.java', 'ParticleEngineMixin.java',
    'RenderOptimizer.java', 'ParticleManagerMixin.java',
}


def main():
    changed = 0
    skipped = 0
    for dp, _, fs in os.walk(ROOT):
        for f in fs:
            if not f.endswith('.java'):
                continue
            if f in NATIVE:
                skipped += 1
                continue
            if translate(os.path.join(dp, f)):
                changed += 1
    print('translated %d files, skipped %d native' % (changed, skipped))


if __name__ == '__main__':
    main()
