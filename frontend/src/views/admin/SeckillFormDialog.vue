<script setup lang="ts">
import { ref, reactive, watch, computed } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { SeckillProduct } from '@/types/api'

const props = defineProps<{
  visible: boolean
  editData: SeckillProduct | null
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'submit', data: { productId: number; skuId: number; seckillPrice: number; totalStock: number; startTime: string; endTime: string }): void
}>()

const formRef = ref<FormInstance>()
const loading = ref(false)
const isEdit = computed(() => !!props.editData)

const form = reactive({
  productId: undefined as number | undefined,
  skuId: undefined as number | undefined,
  seckillPrice: undefined as number | undefined,
  totalStock: undefined as number | undefined,
  startTime: '' as string,
  endTime: '' as string,
})

const rules: FormRules = {
  productId: [{ required: true, message: '请输入商品ID', trigger: 'blur' }],
  skuId: [{ required: true, message: '请输入SKU ID', trigger: 'blur' }],
  seckillPrice: [{ required: true, message: '请输入秒杀价格', trigger: 'blur' }],
  totalStock: [{ required: true, message: '请输入库存数量', trigger: 'blur' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [
    { required: true, message: '请选择结束时间', trigger: 'change' },
    {
      validator: (_rule: any, value: string, callback: any) => {
        if (value && form.startTime && new Date(value) <= new Date(form.startTime)) {
          callback(new Error('结束时间必须大于开始时间'))
        } else {
          callback()
        }
      },
      trigger: 'change',
    },
  ],
}

// 监听 visible 变化，编辑模式时填充表单
watch(
  () => props.visible,
  (val) => {
    if (val && props.editData) {
      form.productId = props.editData.productId
      form.skuId = props.editData.skuId
      form.seckillPrice = props.editData.seckillPrice
      form.totalStock = props.editData.totalStock
      form.startTime = props.editData.startTime
      form.endTime = props.editData.endTime
    } else if (val && !props.editData) {
      // 创建模式清空表单
      resetForm()
    }
  }
)

function resetForm() {
  form.productId = undefined
  form.skuId = undefined
  form.seckillPrice = undefined
  form.totalStock = undefined
  form.startTime = ''
  form.endTime = ''
  formRef.value?.resetFields()
}

function handleClose() {
  emit('update:visible', false)
  resetForm()
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  emit('submit', {
    productId: form.productId!,
    skuId: form.skuId!,
    seckillPrice: form.seckillPrice!,
    totalStock: form.totalStock!,
    startTime: form.startTime,
    endTime: form.endTime,
  })
}
</script>

<template>
  <el-dialog
    :model-value="visible"
    :title="isEdit ? '编辑秒杀活动' : '创建秒杀活动'"
    width="520px"
    destroy-on-close
    @close="handleClose"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
      <el-form-item label="商品ID" prop="productId">
        <el-input-number
          v-model="form.productId"
          :min="1"
          controls-position="right"
          placeholder="请输入商品ID"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="SKU ID" prop="skuId">
        <el-input-number
          v-model="form.skuId"
          :min="1"
          controls-position="right"
          placeholder="请输入SKU ID"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="秒杀价格" prop="seckillPrice">
        <el-input-number
          v-model="form.seckillPrice"
          :min="0"
          :precision="2"
          :step="0.01"
          controls-position="right"
          placeholder="请输入秒杀价格"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="库存数量" prop="totalStock">
        <el-input-number
          v-model="form.totalStock"
          :min="1"
          controls-position="right"
          placeholder="请输入库存数量"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="开始时间" prop="startTime">
        <el-date-picker
          v-model="form.startTime"
          type="datetime"
          placeholder="请选择开始时间"
          format="YYYY-MM-DD HH:mm:ss"
          value-format="YYYY-MM-DDTHH:mm:ss"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="结束时间" prop="endTime">
        <el-date-picker
          v-model="form.endTime"
          type="datetime"
          placeholder="请选择结束时间"
          format="YYYY-MM-DD HH:mm:ss"
          value-format="YYYY-MM-DDTHH:mm:ss"
          style="width: 100%"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="handleClose">取消</el-button>
      <el-button type="primary" :loading="loading" @click="handleSubmit">
        {{ isEdit ? '保存' : '创建' }}
      </el-button>
    </template>
  </el-dialog>
</template>
