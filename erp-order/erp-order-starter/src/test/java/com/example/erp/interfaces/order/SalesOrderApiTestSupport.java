package com.example.erp.interfaces.order;

import com.example.erp.application.order.port.InventoryPort;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 销售订单接口集成测试公共基类：真实 MySQL + MockMvc；库存端口 mock；测试方法内事务回滚，不污染数据库。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
abstract class SalesOrderApiTestSupport {

    protected static final MediaType JSON = MediaType.APPLICATION_JSON;

    protected static final String CREATE_BODY = """
            {
              "customerId": 100,
              "customerName": "集成测试客户",
              "warehouseId": 10,
              "items": [
                {"productId": 1, "productName": "商品A", "quantity": 2, "unitPrice": 10.00},
                {"productId": 2, "productName": "商品B", "quantity": 3, "unitPrice": 5.00}
              ]
            }
            """;

    protected static final String OPERATOR_BODY = "{\"operatorId\": 99}";

    @Autowired
    protected MockMvc mockMvc;

    @MockitoBean
    protected InventoryPort inventoryPort;

    protected long createOrder() throws Exception {
        return createOrder(CREATE_BODY);
    }

    protected long createOrder(String body) throws Exception {
        String response = mockMvc.perform(post("/api/sales-orders")
                        .contentType(JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.data.id")).longValue();
    }

    protected void assertStatus(long id, String expected) throws Exception {
        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(expected));
    }

    protected void postTransition(long id, String action, ResultMatcher expected) throws Exception {
        mockMvc.perform(post("/api/sales-orders/{id}/" + action, id)
                        .contentType(JSON).content(OPERATOR_BODY))
                .andExpect(expected);
    }
}
