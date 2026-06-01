package com.ecommerce.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.user.dto.AddressRequest;
import com.ecommerce.user.entity.UserAddress;
import com.ecommerce.user.mapper.UserAddressMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AddressServiceTest {

    @Autowired
    private AddressService addressService;

    @Autowired
    private UserAddressMapper addressMapper;

    private static final Long TEST_USER_ID = 99999L;

    @AfterEach
    void cleanup() {
        addressMapper.delete(
                new LambdaQueryWrapper<UserAddress>().eq(UserAddress::getUserId, TEST_USER_ID)
        );
    }

    @Test
    void testAddAndGetList() {
        AddressRequest request = new AddressRequest();
        request.setReceiverName("张三");
        request.setPhone("13800138000");
        request.setProvince("北京市");
        request.setCity("北京市");
        request.setDistrict("朝阳区");
        request.setDetail("望京街道XX号");
        request.setIsDefault(1);

        Long id = addressService.addAddress(TEST_USER_ID, request);
        assertNotNull(id);

        List<UserAddress> list = addressService.listByUserId(TEST_USER_ID);
        assertEquals(1, list.size());
        assertEquals("张三", list.get(0).getReceiverName());
        assertEquals(1, list.get(0).getIsDefault());
    }

    @Test
    void testUpdateAddress() {
        AddressRequest request = new AddressRequest();
        request.setReceiverName("李四");
        request.setPhone("13800138001");
        request.setProvince("上海市");
        request.setCity("上海市");
        request.setDistrict("浦东新区");
        request.setDetail("陆家嘴XX号");

        Long id = addressService.addAddress(TEST_USER_ID, request);

        AddressRequest update = new AddressRequest();
        update.setReceiverName("王五");
        update.setPhone("13800138002");
        update.setProvince("上海市");
        update.setCity("上海市");
        update.setDistrict("徐汇区");
        update.setDetail("漕河泾XX号");
        update.setIsDefault(1);

        addressService.updateAddress(TEST_USER_ID, id, update);

        List<UserAddress> list = addressService.listByUserId(TEST_USER_ID);
        assertEquals(1, list.size());
        assertEquals("王五", list.get(0).getReceiverName());
        assertEquals("徐汇区", list.get(0).getDistrict());
    }

    @Test
    void testDeleteAddress() {
        AddressRequest request = new AddressRequest();
        request.setReceiverName("赵六");
        request.setPhone("13800138003");
        request.setProvince("广东省");
        request.setCity("广州市");
        request.setDistrict("天河区");
        request.setDetail("天河路XX号");

        Long id = addressService.addAddress(TEST_USER_ID, request);
        addressService.deleteAddress(TEST_USER_ID, id);

        List<UserAddress> list = addressService.listByUserId(TEST_USER_ID);
        assertTrue(list.isEmpty());
    }

    @Test
    void testDefaultAddressClearedOnNewDefault() {
        AddressRequest req1 = new AddressRequest();
        req1.setReceiverName("第一个");
        req1.setPhone("13800000001");
        req1.setProvince("北京市");
        req1.setCity("北京市");
        req1.setDistrict("海淀区");
        req1.setDetail("中关村XX号");
        req1.setIsDefault(1);

        AddressRequest req2 = new AddressRequest();
        req2.setReceiverName("第二个");
        req2.setPhone("13800000002");
        req2.setProvince("北京市");
        req2.setCity("北京市");
        req2.setDistrict("西城区");
        req2.setDetail("金融街XX号");
        req2.setIsDefault(1);

        addressService.addAddress(TEST_USER_ID, req1);
        addressService.addAddress(TEST_USER_ID, req2);

        List<UserAddress> list = addressService.listByUserId(TEST_USER_ID);
        long defaultCount = list.stream().filter(a -> a.getIsDefault() == 1).count();
        assertEquals(1, defaultCount);
        assertEquals("第二个", addressService.getDefaultAddress(TEST_USER_ID).getReceiverName());
    }
}
