<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getAddressList, addAddress, updateAddress, deleteAddress } from '@/api/address'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { UserAddress } from '@/types/api'
import AddressForm from '@/components/AddressForm.vue'

const addresses = ref<UserAddress[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const editingAddress = ref<UserAddress | null>(null)
const submitLoading = ref(false)

async function fetchAddresses() {
  loading.value = true
  try {
    const res: any = await getAddressList()
    addresses.value = res.data || []
  } catch {
  } finally {
    loading.value = false
  }
}

function openAddDialog() {
  editingAddress.value = null
  dialogVisible.value = true
}

function openEditDialog(address: UserAddress) {
  editingAddress.value = {
    receiverName: address.receiverName,
    phone: address.phone,
    province: address.province,
    city: address.city,
    district: address.district,
    detail: address.detail,
    isDefault: address.isDefault,
  }
  dialogVisible.value = true
}

async function handleAddressSubmit(data: {
  receiverName: string
  phone: string
  province: string
  city: string
  district: string
  detail: string
  isDefault: number
}) {
  submitLoading.value = true
  try {
    if (editingAddress.value) {
      await updateAddress(editingAddress.value.id, data)
      ElMessage.success('地址已更新')
    } else {
      await addAddress(data)
      ElMessage.success('地址已添加')
    }
    dialogVisible.value = false
    editingAddress.value = null
    await fetchAddresses()
  } catch {
  } finally {
    submitLoading.value = false
  }
}

async function handleDelete(address: UserAddress) {
  try {
    await ElMessageBox.confirm(
      `确定要删除「${address.receiverName} - ${address.province}${address.city}${address.district}${address.detail}」吗？`,
      '删除确认',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' }
    )
    await deleteAddress(address.id)
    ElMessage.success('地址已删除')
    await fetchAddresses()
  } catch {
  }
}

function formatFullAddress(addr: UserAddress): string {
  return `${addr.province}${addr.city}${addr.district}${addr.detail}`
}

onMounted(() => {
  fetchAddresses()
})
</script>

<template>
  <div class="address-page">
    <div class="page-header">
      <h2>地址管理</h2>
      <el-button type="primary" @click="openAddDialog">新增地址</el-button>
    </div>

    <div v-loading="loading" class="address-list">
      <el-empty v-if="!loading && addresses.length === 0" description="暂无收货地址，请点击上方按钮添加" />

      <el-card
        v-for="addr in addresses"
        :key="addr.id"
        class="address-card"
        shadow="hover"
      >
        <div class="address-content">
          <div class="address-header">
            <span class="receiver-name">{{ addr.receiverName }}</span>
            <span class="phone">{{ addr.phone }}</span>
            <el-tag v-if="addr.isDefault === 1" type="success" size="small" class="default-tag">
              默认
            </el-tag>
          </div>
          <div class="address-text">{{ formatFullAddress(addr) }}</div>
        </div>
        <div class="address-actions">
          <el-button text type="primary" size="small" @click="openEditDialog(addr)">
            编辑
          </el-button>
          <el-button text type="danger" size="small" @click="handleDelete(addr)">
            删除
          </el-button>
        </div>
      </el-card>
    </div>

    <AddressForm
      v-model="dialogVisible"
      :address-data="editingAddress"
      :loading="submitLoading"
      @submit="handleAddressSubmit"
    />
  </div>
</template>

<style scoped>
.address-page {
  max-width: 800px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.page-header h2 {
  font-size: 20px;
  font-weight: 600;
}

.address-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.address-card {
  border-radius: 8px;
}

.address-card :deep(.el-card__body) {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.address-content {
  flex: 1;
}

.address-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 8px;
}

.receiver-name {
  font-size: 16px;
  font-weight: 600;
}

.phone {
  color: #666;
  font-size: 14px;
}

.default-tag {
  margin-left: auto;
}

.address-text {
  color: #666;
  font-size: 14px;
  line-height: 1.5;
}

.address-actions {
  display: flex;
  gap: 4px;
  flex-shrink: 0;
}
</style>
