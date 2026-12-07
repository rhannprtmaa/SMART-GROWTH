package id.co.raihan.smartgrowth.data.retrofit

import id.co.raihan.smartgrowth.data.dto.UpdateUserRequestDto
import id.co.raihan.smartgrowth.data.retrofit.response.ServiceResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.PATCH
import retrofit2.http.Path

interface ApiService {

    @PATCH("users/update-profile/{id}")
    suspend fun UpdateUsers(
        @Path("id") id: String,
        @Body request: UpdateUserRequestDto
    ): Response<ServiceResponse>
}
