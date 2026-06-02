<script setup lang="ts">
import { ref, computed, onMounted, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Delete, Plus } from '@element-plus/icons-vue'
import type { UploadRequestOptions } from 'element-plus'
import type { ProductDetail, SkuItem } from '@/types/api'
import { getProductDetail } from '@/api/product'
import {
  createProduct,
  updateProduct,
  uploadProductImage,
  type ProductSkuDTO,
} from '@/api/admin/product'
import { getCategoryList } from '@/api/admin/category'
import type { Category } from '@/types/api'
import { resolveImageUrl } from '@/utils/image'
import type { FormInstance, FormRules } from 'element-plus'

const route = useRoute()
const router = useRouter()
const formRef = ref<FormInstance>()

const isEditMode = computed(() => route.path.startsWith('/admin/products/edit'))
const productId = computed(() => {
  const id = route.params.id as string
  return id ? Number(id) : 0
})

const submitting = ref(false)
const pageLoading = ref(false)
const categories = ref<Category[]>([])

interface SkuRow {
  skuName: string
  price: number
  stock: number
}

const form = reactive({
  name: '',
  categoryId: undefined as number | undefined,
  mainImage: '',
  images: [] as string[],
  description: '',
  price: 0,
  status: 0,
})
const skuList = ref<SkuRow[]>([
  { skuName: '', price: 0, stock: 0 },
])

const rules: FormRules = {
  name: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请输入分类ID', trigger: 'blur' }],
  price: [{ required: true, message: '请输入商品价格', trigger: 'blur' }],
}

const mainImageUploading = ref(false)
const imagesUploading = ref(false)

async function handleMainImageUpload(options: UploadRequestOptions) {
  mainImageUploading.value = true
  try {
    const res: any = await uploadProductImage(options.file)
    form.mainImage = res.data || ''
    ElMessage.success('主图上传成功')
  } catch {
    ElMessage.error('主图上传失败')
  } finally {
    mainImageUploading.value = false
  }
}

async function handleImagesUpload(options: UploadRequestOptions) {
  imagesUploading.value = true
  try {
    const res: any = await uploadProductImage(options.file)
    const url = res.data || ''
    if (url) {
      form.images.push(url)
      ElMessage.success('图片上传成功')
    }
  } catch {
    ElMessage.error('图片上传失败')
  } finally {
    imagesUploading.value = false
  }
}

function removeImage(index: number) {
  form.images.splice(index, 1)
}

function addSkuRow() {
  skuList.value.push({ skuName: '', price: 0, stock: 0 })
}

function removeSkuRow(index: number) {
  if (skuList.value.length > 1) {
    skuList.value.splice(index, 1)
  }
}

async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    ElMessage.warning('请填写必填字段')
    return
  }

  submitting.value = true
  try {
    const skuDTOs: ProductSkuDTO[] = skuList.value
      .filter((s) => s.skuName.trim())
      .map((s) => ({
        skuName: s.skuName,
        price: Number(s.price) || 0,
        stock: Number(s.stock) || 0,
      }))

    if (isEditMode.value) {
      await updateProduct(productId.value, {
        name: form.name,
        categoryId: form.categoryId,
        mainImage: form.mainImage,
        images: form.images,
        description: form.description,
        price: Number(form.price) || 0,
        status: form.status,
        skuList: skuDTOs,
      })
      ElMessage.success('商品更新成功')
    } else {
      await createProduct({
        name: form.name,
        categoryId: form.categoryId || 0,
        mainImage: form.mainImage,
        images: form.images,
        description: form.description,
        price: Number(form.price) || 0,
        status: form.status,
        skuList: skuDTOs,
      })
      ElMessage.success('商品创建成功')
    }
    router.push('/admin/products')
  } catch {} finally {
    submitting.value = false
  }
}

function handleCancel() {
  router.push('/admin/products')
}

async function loadProduct() {
  if (!isEditMode.value || !productId.value) return

  pageLoading.value = true
  try {
    const res: any = await getProductDetail(productId.value)
    const product: ProductDetail = res.data
    if (product) {
      form.name = product.name
      form.categoryId = product.categoryId
      form.mainImage = product.mainImage || ''
      form.images = product.images || []
      form.description = product.description
      form.price = product.price
      form.status = product.status

      if (product.skuList && product.skuList.length > 0) {
        skuList.value = product.skuList.map((s: SkuItem) => ({
          skuName: s.skuName,
          price: s.price,
          stock: s.stock,
        }))
      }
    }
  } catch {
    ElMessage.error('加载商品信息失败')
    router.push('/admin/products')
  } finally {
    pageLoading.value = false
  }
}

onMounted(() => {
  getCategoryList().then((res: any) => {
    categories.value = res.data || []
  }).catch(() => {})
  loadProduct()
})
</script>

<template>
  <div v-loading="pageLoading" class="product-form-page">
    <el-card shadow="hover" class="form-card">
      <template #header>
        <div class="form-card__header">
          <span class="form-card__title">{{ isEditMode ? '编辑商品' : '创建商品' }}</span>
          <el-button text @click="handleCancel">返回列表</el-button>
        </div>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" style="max-width: 700px">
        <el-form-item label="商品名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入商品名称" maxlength="100" show-word-limit />
        </el-form-item>

        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
            <el-option v-for="cat in categories" :key="cat.id" :label="cat.name" :value="cat.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="价格" prop="price">
          <el-input-number v-model="form.price" :min="0" :precision="2" :step="0.01" controls-position="right" style="width: 200px" />
        </el-form-item>

        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="上架" inactive-text="下架" />
        </el-form-item>

        <el-form-item label="主图">
          <div class="upload-section">
            <div v-if="form.mainImage" class="upload-preview">
              <el-image :src="resolveImageUrl(form.mainImage)" fit="cover" style="width: 120px; height: 120px; border-radius: 4px" />
              <el-button class="upload-preview__remove" type="danger" :icon="Delete" circle size="small" @click="form.mainImage = ''" />
            </div>
            <el-upload v-else :show-file-list="false" :http-request="handleMainImageUpload" accept="image/*">
              <el-button type="primary" :loading="mainImageUploading">上传主图</el-button>
            </el-upload>
          </div>
        </el-form-item>

        <el-form-item label="商品图片">
          <div class="upload-section">
            <div class="upload-images-grid">
              <div v-for="(img, index) in form.images" :key="index" class="upload-preview">
                <el-image :src="resolveImageUrl(img)" fit="cover" style="width: 120px; height: 120px; border-radius: 4px" />
                <el-button class="upload-preview__remove" type="danger" :icon="Delete" circle size="small" @click="removeImage(index)" />
              </div>
              <el-upload :show-file-list="false" :http-request="handleImagesUpload" accept="image/*">
                <div class="upload-add-btn">
                  <el-icon :size="24"><Plus /></el-icon>
                  <span>添加图片</span>
                </div>
              </el-upload>
            </div>
          </div>
        </el-form-item>

        <el-form-item label="商品描述">
          <el-input v-model="form.description" type="textarea" :rows="4" placeholder="请输入商品描述" maxlength="2000" show-word-limit />
        </el-form-item>

        <el-form-item label="SKU 列表">
          <div class="sku-section">
            <div v-for="(sku, index) in skuList" :key="index" class="sku-row">
              <el-input v-model="sku.skuName" placeholder="规格名称" style="width: 180px" />
              <el-input-number v-model="sku.price" :min="0" :precision="2" :step="0.01" controls-position="right" placeholder="价格" style="width: 140px" />
              <el-input-number v-model="sku.stock" :min="0" :step="1" controls-position="right" placeholder="库存" style="width: 120px" />
              <el-button type="danger" :icon="Delete" circle size="small" :disabled="skuList.length <= 1" @click="removeSkuRow(index)" />
            </div>
            <el-button type="primary" plain :icon="Plus" @click="addSkuRow">添加 SKU</el-button>
          </div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="handleSubmit">
            {{ isEditMode ? '更新商品' : '创建商品' }}
          </el-button>
          <el-button @click="handleCancel">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.product-form-page {
  width: 100%;
}

.form-card {
  border-radius: 8px;
}

.form-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.form-card__title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
}

.upload-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.upload-preview {
  position: relative;
  display: inline-block;
}

.upload-preview__remove {
  position: absolute;
  top: 4px;
  right: 4px;
  opacity: 0.8;
}

.upload-preview__remove:hover {
  opacity: 1;
}

.upload-images-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.upload-add-btn {
  width: 120px;
  height: 120px;
  border: 1px dashed #dcdfe6;
  border-radius: 4px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: #909399;
  font-size: 12px;
  cursor: pointer;
  transition: border-color 0.2s;
}

.upload-add-btn:hover {
  border-color: #409eff;
  color: #409eff;
}

.sku-section {
  width: 100%;
}

.sku-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
</style>
