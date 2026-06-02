<script setup lang="ts">
import { ref, reactive, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'

const props = defineProps<{
  modelValue?: boolean
  addressData?: {
    receiverName: string
    phone: string
    province: string
    city: string
    district: string
    detail: string
    isDefault: number
  } | null
  loading?: boolean
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'submit', data: {
    receiverName: string
    phone: string
    province: string
    city: string
    district: string
    detail: string
    isDefault: number
  }): void
}>()

const formRef = ref<FormInstance>()
const visible = ref(false)

const form = reactive({
  receiverName: '',
  phone: '',
  province: '',
  city: '',
  district: '',
  detail: '',
  isDefault: 0 as number,
})

const rules: FormRules = {
  receiverName: [
    { required: true, message: '请输入收货人姓名', trigger: 'blur' },
  ],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' },
  ],
  province: [{ required: true, message: '请输入省份', trigger: 'blur' }],
  city: [{ required: true, message: '请输入城市', trigger: 'blur' }],
  district: [{ required: true, message: '请输入区/县', trigger: 'blur' }],
  detail: [{ required: true, message: '请输入详细地址', trigger: 'blur' }],
}

watch(() => props.modelValue, (val) => {
  visible.value = val ?? false
  if (val && props.addressData) {
    Object.assign(form, props.addressData)
  } else if (val) {
    resetForm()
  }
}, { immediate: true })

watch(visible, (val) => {
  emit('update:modelValue', val)
})

function resetForm() {
  form.receiverName = ''
  form.phone = ''
  form.province = ''
  form.city = ''
  form.district = ''
  form.detail = ''
  form.isDefault = 0
  formRef.value?.resetFields()
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  emit('submit', { ...form })
}

function handleClose() {
  visible.value = false
  resetForm()
}

defineExpose({ resetForm })
</script>

<template>
  <el-dialog
    :model-value="visible"
    :title="addressData ? '编辑地址' : '新增地址'"
    width="500px"
    @close="handleClose"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
      <el-form-item label="收货人" prop="receiverName">
        <el-input v-model="form.receiverName" placeholder="请输入收货人姓名" />
      </el-form-item>
      <el-form-item label="手机号" prop="phone">
        <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="11" />
      </el-form-item>
      <el-form-item label="省份" prop="province">
        <el-input v-model="form.province" placeholder="请输入省份" />
      </el-form-item>
      <el-form-item label="城市" prop="city">
        <el-input v-model="form.city" placeholder="请输入城市" />
      </el-form-item>
      <el-form-item label="区/县" prop="district">
        <el-input v-model="form.district" placeholder="请输入区/县" />
      </el-form-item>
      <el-form-item label="详细地址" prop="detail">
        <el-input
          v-model="form.detail"
          type="textarea"
          :rows="2"
          placeholder="请输入详细地址"
          maxlength="200"
          show-word-limit
        />
      </el-form-item>
      <el-form-item label="默认地址">
        <el-switch
          v-model="form.isDefault"
          :active-value="1"
          :inactive-value="0"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="handleClose">取消</el-button>
      <el-button type="primary" :loading="loading" @click="handleSubmit">
        {{ addressData ? '保存' : '新增' }}
      </el-button>
    </template>
  </el-dialog>
</template>
