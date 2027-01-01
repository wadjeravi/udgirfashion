package com.texity.udgirfashion.user;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminUserApiTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AppUserRepository users;
    @Autowired
    private AddressRepository addresses;
    @Autowired
    private DeliveryPartnerRepository deliveryPartners;

    @BeforeEach
    void reset() {
        addresses.deleteAll();
        deliveryPartners.deleteAll();
        users.deleteAll();
    }

    @Test
    void createsCustomerWithAddressesWithoutAnyAdminId() throws Exception {
        String body = create("""
                {"phone":"9876543210","email":"Ramesh@Example.com","firstName":"Ramesh","lastName":"Patil",
                 "role":"customer",
                 "addresses":[
                   {"addressLine1":"House 12","city":"Udgir","state":"Maharashtra","stateCode":"27","pincode":"413517"},
                   {"contactFirstName":"Sita","contactPhone":"9000000009","addressLine1":"Shop 4","city":"Latur",
                    "state":"Maharashtra","stateCode":"27","pincode":"413512","lat":18.4,"lng":76.56}
                 ]}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.status").value("ACTIVE"))
                .andExpect(jsonPath("$.user.email").value("ramesh@example.com"))
                .andExpect(jsonPath("$.user.hasPassword").value(false))
                .andExpect(jsonPath("$.addresses[0].contactFirstName").value("Ramesh"))
                .andExpect(jsonPath("$.addresses[0].contactPhone").value("9876543210"))
                .andExpect(jsonPath("$.addresses[0].isDefault").value(true))
                .andExpect(jsonPath("$.addresses[1].contactFirstName").value("Sita"))
                .andExpect(jsonPath("$.addresses[1].isDefault").value(false))
                .andExpect(jsonPath("$.deliveryPartner").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        Integer id = JsonPath.read(body, "$.user.id");
        mvc.perform(get("/api/admin/users/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.addresses.length()").value(2));
    }

    @Test
    void createsDeliveryPartnerAndAdmin() throws Exception {
        create("""
                {"phone":"9111111111","firstName":"Raju","role":"DELIVERY",
                 "deliveryPartner":{"vehicleType":"bike","vehicleNo":"MH24AB1234","basePincode":"413517"}}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deliveryPartner.vehicleType").value("BIKE"))
                .andExpect(jsonPath("$.deliveryPartner.payoutPerDelivery").value(40.00));

        String admin = create("""
                {"phone":"9222222222","firstName":"Asha","role":"ADMIN","password":"admin-pass-123"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.hasPassword").value(true))
                .andReturn().getResponse().getContentAsString();
        Integer adminId = JsonPath.read(admin, "$.user.id");
        assertThat(users.findById(adminId.longValue()).orElseThrow().isActiveAdmin()).isTrue();

        mvc.perform(get("/api/admin/users").param("role", "DELIVERY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].phone").value("9111111111"));
    }

    @Test
    void savesCreatedBy() throws Exception {
        mvc.perform(post("/api/admin/users").param("createdBy", "77")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"9333333333\",\"role\":\"MERCHANT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.createdBy").value(77));
    }

    @Test
    void rejectsBadInput() throws Exception {
        create("{\"phone\":\"9444444444\",\"role\":\"CUSTOMER\"}").andExpect(status().isCreated());
        create("{\"phone\":\"9444444444\",\"role\":\"CUSTOMER\"}").andExpect(status().isConflict());
        create("{\"phone\":\"12345\",\"role\":\"CUSTOMER\"}").andExpect(status().isBadRequest());
        create("{\"phone\":\"9555555555\",\"role\":\"KING\"}").andExpect(status().isBadRequest());
        create("{\"phone\":\"9555555555\",\"role\":\"ADMIN\"}").andExpect(status().isBadRequest());
        create("{\"phone\":\"9555555555\",\"role\":\"CUSTOMER\",\"deliveryPartner\":{}}")
                .andExpect(status().isBadRequest());
        create("""
                {"phone":"9555555555","role":"CUSTOMER",
                 "addresses":[{"addressLine1":"x","city":"Udgir","state":"MH","stateCode":"27","pincode":"413517"}]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "addresses[].contactFirstName is required when the user has no firstName"));
        assertThat(users.findByPhone("9555555555")).isEmpty();
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post("/api/admin/users").contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
