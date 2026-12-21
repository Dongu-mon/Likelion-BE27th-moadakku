

package com.moadakku.admin.service;


import com.moadakku.admin.dto.AdminDashboardResponse;
import org.springframework.stereotype.Service;

@Service
public class AdminService{

    //TODO: 나중에 실제 값으로 교체, 구현
    public AdminDashboardResponse getDashboard(){
        return new AdminDashboardResponse(0,0,0,0);
    }



}
