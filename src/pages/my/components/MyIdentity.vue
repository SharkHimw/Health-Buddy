<script setup>
import editIcon from '../../../assets/edit.svg'
import PetImage from '../../../components/shared/PetImage.vue'
import UserAvatar from '../../../components/shared/UserAvatar.vue'

defineProps({
  userName: { type: String, required: true },
  avatarUrl: { type: String, default: '' },
  pet: { type: Object, required: true },
})

const emit = defineEmits(['edit', 'action'])
</script>

<template>
  <section class="identity" aria-label="个人与宠物档案">
    <div class="identity-cards">
      <div class="user-card">
        <div class="avatar">
          <UserAvatar class="identity-avatar" :src="avatarUrl" :name="userName" />
          <svg class="accent-rays avatar-rays" viewBox="0 0 40 40" aria-hidden="true" focusable="false">
            <path d="M7 17 13 4M20 24 32 15M25 35 38 32" />
          </svg>
        </div>
        <p class="user-name">{{ userName }}</p>
        <button type="button" class="identity-button" @click="emit('edit')">
          <img :src="editIcon" alt="" />
          编辑资料
        </button>
      </div>

      <div class="pet-card">
        <div class="pet-card-surface" aria-hidden="true">
          <div class="pet-art" :class="{ 'full-body': pet.species !== 'GOOSE' }">
            <PetImage class="pet-portrait" pose="gripping" :color="pet.featherColor" alt="" />
            <svg class="accent-rays pet-rays" viewBox="0 0 40 40" aria-hidden="true" focusable="false">
              <path d="M15 34 3 30M23 22 13 12M34 14 30 2" />
            </svg>
          </div>
        </div>
        <div class="pet-title">
          <strong class="pet-name">{{ pet.name }}</strong>
          <span class="level">Lv.{{ pet.level }}</span>
        </div>
        <div class="pet-actions">
          <span>当前陪伴</span>
          <button type="button" class="identity-button" @click="emit('action', 'switch-pet', '切换宠物')">
            切换宠物
          </button>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.identity {
  /* 两层撕纸覆盖在卡片上，沿同一组折点露出白边。 */
  --paper-edge: polygon(
    0 66%, 5% 60%, 10% 64%, 14% 72%, 19% 72%, 24% 58%,
    29% 44%, 34% 43%, 39% 41%, 43% 35%, 48% 25%, 52% 20%,
    57% 29%, 62% 34%, 66% 53%, 71% 58%, 75% 48%, 79% 43%,
    84% 46%, 88% 35%, 93% 32%, 97% 16%, 100% 11%, 100% 100%, 0 100%
  );
  position: relative;
  isolation: isolate;
  overflow: hidden;
  /* 底部仍需裁切撕纸边缘，顶部为倾斜的卡片和插画留出空间。 */
  padding: 27px calc(var(--page-inset) + 3px) 16px;
}

.identity::before,
.identity::after {
  position: absolute;
  inset: auto 0 -2px;
  height: 26px;
  clip-path: var(--paper-edge);
  pointer-events: none;
  content: '';
}

.identity::before { z-index: 1; background: white; transform: translateY(-5px); }
.identity::after { z-index: 2; background: var(--paper); }

.identity-cards {
  position: relative;
  z-index: 0;
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  align-items: end;
  min-height: clamp(172px, 48cqi, 192px);
}

.user-card,
.pet-card {
  position: relative;
  isolation: isolate;
  grid-row: 1;
  min-width: 0;
}

.user-card::before,
.pet-card-surface {
  position: absolute;
  z-index: -1;
  pointer-events: none;
}

.user-card {
  display: grid;
  grid-column: 1 / 7;
  grid-template-columns: minmax(0, 1fr);
  justify-items: center;
  align-content: end;
  align-self: stretch;
  gap: 6px;
  padding: 12px 22px 9px 5px;
  text-align: center;
}

.user-card::before {
  inset: 0 -3px -28px 0;
  border: 1px solid var(--theme-surface, #f8fbf3);
  border-radius: 24px;
  background: linear-gradient(143deg, var(--theme-tint, #e6edda), var(--theme-soft, #d8e4ca) 72%, var(--theme-soft, #d1ddc2));
  box-shadow:
    4px 4px 0 var(--theme-outline, #b9c9aa),
    10px 10px 17px #3141272e,
    -5px 4px 12px #31412730,
    inset 0 1px 0 #ffffff85;
  transform: perspective(500px) rotateX(-14deg) skewY(-7deg);
  content: '';
}

.avatar {
  position: relative;
  display: grid;
  place-items: center;
  width: clamp(52px, 17cqi, 72px);
  aspect-ratio: 1;
  border: 3px solid white;
  border-radius: 50%;
  background: var(--theme-track, #d6ded0);
}

.avatar img { width: 54%; height: 54%; opacity: .65; }
.avatar .identity-avatar { width: 100%; height: 100%; }

.accent-rays {
  position: absolute;
  fill: none;
  stroke: currentColor;
  stroke-width: 4;
  stroke-linecap: round;
  pointer-events: none;
}

.avatar-rays {
  top: -12px;
  right: -21px;
  width: clamp(27px, 8cqi, 34px);
  height: auto;
  color: #fff;
}
.user-name,
.pet-name {
  max-width: 100%;
  overflow: hidden;
  font-size: clamp(22px, 6.5cqi, 28px);
  font-weight: 850;
  line-height: 1.18;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pet-card {
  grid-column: 6 / -1;
  padding: 14px 11px 9px 20px;
  color: #fff;
}

.pet-card-surface {
  inset: -5px -1px -30px -5px;
  border: 1px solid var(--theme-surface, #f5f8ef);
  border-radius: 27px;
  background: linear-gradient(142deg, var(--theme-start, #628a43), var(--theme-end, #537b38) 65%, var(--theme-end, #4d7434));
  box-shadow:
    4px 5px 0 var(--theme-edge, #3f602d),
    8px 9px 16px #283b2338,
    -5px 5px 10px #283b233f,
    inset 0 2px 0 #ffffff30;
  transform: rotate(4deg);
}

.pet-art {
  position: absolute;
  top: -1px;
  left: 50%;
  width: min(77%, 170px);
  /* 插画的卡沿在 viewBox 高度的 80%，让两只翅膀跨过卡面。 */
  transform: translate(-50%, -80%);
}

.pet-portrait { display: block; width: 100%; }
.pet-rays { top: 3%; left: 15%; width: 21%; height: auto; color: var(--theme-accent, #7d9f52); }
.pet-art.full-body { width: min(61%, 128px); transform: translate(-50%, -85%); }
.full-body .pet-rays { top: 12%; left: 0; }

.pet-title,
.pet-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.level {
  flex: none;
  padding: 2px 8px;
  border-radius: 999px;
  color: var(--ink);
  background: var(--theme-soft, #dce9cf);
  font-size: 12px;
  font-weight: 800;
}

.pet-actions { justify-content: space-between; margin-top: 6px; font-size: 12px; font-weight: 700; white-space: nowrap; }
.identity-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  min-height: 38px;
  padding: 4px 10px;
  border-radius: 999px;
  color: var(--ink);
  background: #fcfcfa;
  font-size: 12px;
  font-weight: 800;
  white-space: nowrap;
}

.identity-button img { width: 15px; height: 15px; }

@container buddy (max-width: 350px) {
  .pet-card { padding-inline: 16px 8px; }
  .pet-actions { font-size: 11px; }
  .pet-actions .identity-button { padding-inline: 7px; }
}
</style>
