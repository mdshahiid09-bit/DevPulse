package com.devpulse.data.remote

import com.devpulse.data.remote.dto.ActionsPublicKeyDto
import com.devpulse.data.remote.dto.ActivityEventDto
import com.devpulse.data.remote.dto.AddCollaboratorBodyDto
import com.devpulse.data.remote.dto.ArtifactsResponseDto
import com.devpulse.data.remote.dto.BlobResponseDto
import com.devpulse.data.remote.dto.BranchDto
import com.devpulse.data.remote.dto.CollaboratorDto
import com.devpulse.data.remote.dto.CommitDetailDto
import com.devpulse.data.remote.dto.CommitListItemDto
import com.devpulse.data.remote.dto.CompareCommitsResponseDto
import com.devpulse.data.remote.dto.ContentItemDto
import com.devpulse.data.remote.dto.CreateBlobBodyDto
import com.devpulse.data.remote.dto.CreateCommentBodyDto
import com.devpulse.data.remote.dto.CreateGistBodyDto
import com.devpulse.data.remote.dto.CreateGitCommitBodyDto
import com.devpulse.data.remote.dto.CreateIssueBodyDto
import com.devpulse.data.remote.dto.CreatePullRequestBodyDto
import com.devpulse.data.remote.dto.CreateRefBodyDto
import com.devpulse.data.remote.dto.CreateReleaseBodyDto
import com.devpulse.data.remote.dto.CreateRepoBodyDto
import com.devpulse.data.remote.dto.CreateReviewBodyDto
import com.devpulse.data.remote.dto.CreateTreeBodyDto
import com.devpulse.data.remote.dto.DependabotAlertDto
import com.devpulse.data.remote.dto.DeviceCodeResponseDto
import com.devpulse.data.remote.dto.DiffFileDto
import com.devpulse.data.remote.dto.GistDto
import com.devpulse.data.remote.dto.GitCommitDetailDto
import com.devpulse.data.remote.dto.GitHubPagesDto
import com.devpulse.data.remote.dto.GitRefDto
import com.devpulse.data.remote.dto.IssueCommentDto
import com.devpulse.data.remote.dto.IssueDto
import com.devpulse.data.remote.dto.MergePullRequestBodyDto
import com.devpulse.data.remote.dto.NotificationDto
import com.devpulse.data.remote.dto.OAuthTokenResponseDto
import com.devpulse.data.remote.dto.PullRequestDto
import com.devpulse.data.remote.dto.PutSecretBodyDto
import com.devpulse.data.remote.dto.ReleaseDto
import com.devpulse.data.remote.dto.RepoDto
import com.devpulse.data.remote.dto.RepoTagDto
import com.devpulse.data.remote.dto.SearchCodeResponseDto
import com.devpulse.data.remote.dto.SearchIssuesResponseDto
import com.devpulse.data.remote.dto.SearchReposResponseDto
import com.devpulse.data.remote.dto.SearchUsersResponseDto
import com.devpulse.data.remote.dto.SecretsListDto
import com.devpulse.data.remote.dto.UpdateGistBodyDto
import com.devpulse.data.remote.dto.UpdateIssueBodyDto
import com.devpulse.data.remote.dto.UpdatePullRequestBodyDto
import com.devpulse.data.remote.dto.UpdateRefBodyDto
import com.devpulse.data.remote.dto.UpdateReleaseBodyDto
import com.devpulse.data.remote.dto.UpdateRepoBodyDto
import com.devpulse.data.remote.dto.UpdateTopicsBodyDto
import com.devpulse.data.remote.dto.UserDto
import com.devpulse.data.remote.dto.WorkflowDispatchBodyDto
import com.devpulse.data.remote.dto.WorkflowJobsResponseDto
import com.devpulse.data.remote.dto.WorkflowRunsResponseDto
import com.devpulse.data.remote.dto.WorkflowsResponseDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

interface GitHubApiService {

    @GET("user")
    suspend fun getAuthenticatedUser(
        @Header("Authorization") authOverride: String? = null
    ): Response<UserDto>

    @GET("user/repos")
    suspend fun getUserRepos(
        @Query("sort") sort: String = "updated",
        @Query("affiliation") affiliation: String = "owner,collaborator,organization_member",
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 50
    ): List<RepoDto>

    @GET("search/repositories")
    suspend fun searchRepositories(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 30
    ): SearchReposResponseDto

    @GET("repos/{owner}/{repo}")
    suspend fun getRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): RepoDto

    @POST("user/repos")
    suspend fun createRepository(@Body body: CreateRepoBodyDto): RepoDto

    @PATCH("repos/{owner}/{repo}")
    suspend fun updateRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: UpdateRepoBodyDto
    ): RepoDto

    @PUT("repos/{owner}/{repo}/topics")
    suspend fun replaceTopics(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: UpdateTopicsBodyDto
    ): Response<ResponseBody>

    @DELETE("repos/{owner}/{repo}")
    suspend fun deleteRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<Unit>

    @GET("user/starred/{owner}/{repo}")
    suspend fun checkIfStarred(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<Unit>

    @PUT("user/starred/{owner}/{repo}")
    suspend fun starRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<Unit>

    @DELETE("user/starred/{owner}/{repo}")
    suspend fun unstarRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<Unit>

    @POST("repos/{owner}/{repo}/forks")
    suspend fun forkRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): RepoDto

    @GET("repos/{owner}/{repo}/readme")
    @Headers("Accept: application/vnd.github.raw+json")
    suspend fun getReadmeRaw(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("ref") ref: String? = null
    ): Response<ResponseBody>

    @GET("repos/{owner}/{repo}/branches")
    suspend fun getBranches(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 100
    ): List<BranchDto>

    @POST("repos/{owner}/{repo}/git/refs")
    suspend fun createRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateRefBodyDto
    ): GitRefDto

    @DELETE("repos/{owner}/{repo}/git/refs/heads/{branch}")
    suspend fun deleteBranchRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("branch", encoded = true) branch: String
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/commits")
    suspend fun getCommits(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("sha") sha: String,
        @Query("per_page") perPage: Int = 30
    ): List<CommitListItemDto>

    @GET("repos/{owner}/{repo}/commits/{sha}")
    suspend fun getCommitDetail(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("sha") sha: String
    ): CommitDetailDto

    @GET("repos/{owner}/{repo}/contents/{path}")
    suspend fun getDirectoryContents(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("path", encoded = true) path: String,
        @Query("ref") ref: String
    ): List<ContentItemDto>

    @GET("repos/{owner}/{repo}/contents/{path}")
    suspend fun getFileContent(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("path", encoded = true) path: String,
        @Query("ref") ref: String
    ): ContentItemDto

    @GET("repos/{owner}/{repo}/git/ref/heads/{branch}")
    suspend fun getBranchRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("branch", encoded = true) branch: String
    ): GitRefDto

    @GET("repos/{owner}/{repo}/git/commits/{sha}")
    suspend fun getGitCommit(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("sha") sha: String
    ): GitCommitDetailDto

    @POST("repos/{owner}/{repo}/git/blobs")
    suspend fun createBlob(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateBlobBodyDto
    ): BlobResponseDto

    @POST("repos/{owner}/{repo}/git/trees")
    suspend fun createTree(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateTreeBodyDto
    ): BlobResponseDto

    @POST("repos/{owner}/{repo}/git/commits")
    suspend fun createGitCommit(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateGitCommitBodyDto
    ): BlobResponseDto

    @PATCH("repos/{owner}/{repo}/git/refs/heads/{branch}")
    suspend fun updateBranchRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("branch", encoded = true) branch: String,
        @Body body: UpdateRefBodyDto
    ): GitRefDto

    @GET("repos/{owner}/{repo}/collaborators")
    suspend fun getCollaborators(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): List<CollaboratorDto>

    @PUT("repos/{owner}/{repo}/collaborators/{username}")
    suspend fun addCollaborator(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("username") username: String,
        @Body body: AddCollaboratorBodyDto
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/secrets")
    suspend fun getActionsSecrets(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): SecretsListDto

    @DELETE("repos/{owner}/{repo}/actions/secrets/{secretName}")
    suspend fun deleteActionsSecret(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("secretName") secretName: String
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/releases")
    suspend fun getReleases(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): List<ReleaseDto>

    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): ReleaseDto

    @POST("repos/{owner}/{repo}/releases")
    suspend fun createRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateReleaseBodyDto
    ): ReleaseDto

    @GET("users/{username}/received_events")
    suspend fun getReceivedEvents(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30
    ): List<ActivityEventDto>

    @GET("repos/{owner}/{repo}/actions/workflows")
    suspend fun getWorkflows(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): WorkflowsResponseDto

    @GET("repos/{owner}/{repo}/actions/runs")
    suspend fun getWorkflowRuns(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 30
    ): WorkflowRunsResponseDto

    @GET("repos/{owner}/{repo}/actions/runs/{runId}/jobs")
    suspend fun getRunJobs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): WorkflowJobsResponseDto

    @GET("repos/{owner}/{repo}/actions/jobs/{jobId}/logs")
    @Streaming
    suspend fun getJobLogs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("jobId") jobId: Long
    ): Response<ResponseBody>

    @POST("repos/{owner}/{repo}/actions/workflows/{workflowId}/dispatches")
    suspend fun dispatchWorkflow(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflowId") workflowId: Long,
        @Body body: WorkflowDispatchBodyDto
    ): Response<Unit>

    @POST("repos/{owner}/{repo}/actions/runs/{runId}/rerun")
    suspend fun rerunAllJobs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): Response<Unit>

    @POST("repos/{owner}/{repo}/actions/runs/{runId}/rerun-failed-jobs")
    suspend fun rerunFailedJobs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): Response<Unit>

    @POST("repos/{owner}/{repo}/actions/runs/{runId}/cancel")
    suspend fun cancelRun(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): Response<Unit>

    @DELETE("repos/{owner}/{repo}/actions/runs/{runId}/logs")
    suspend fun deleteRunLogs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/runs/{runId}/artifacts")
    suspend fun getRunArtifacts(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): ArtifactsResponseDto

    @GET("repos/{owner}/{repo}/pulls")
    suspend fun getPullRequests(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open"
    ): List<PullRequestDto>

    @GET("repos/{owner}/{repo}/pulls/{number}/files")
    suspend fun getPullRequestFiles(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("number") number: Int
    ): List<DiffFileDto>

    @POST("repos/{owner}/{repo}/pulls")
    suspend fun createPullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreatePullRequestBodyDto
    ): PullRequestDto

    @POST("repos/{owner}/{repo}/pulls/{number}/reviews")
    suspend fun submitPullRequestReview(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("number") number: Int,
        @Body body: CreateReviewBodyDto
    ): Response<ResponseBody>

    @PUT("repos/{owner}/{repo}/pulls/{number}/merge")
    suspend fun mergePullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("number") number: Int,
        @Body body: MergePullRequestBodyDto
    ): Response<ResponseBody>

    @GET("search/issues")
    suspend fun searchIssues(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 30
    ): SearchIssuesResponseDto

    @GET("repos/{owner}/{repo}/issues")
    suspend fun getIssues(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open"
    ): List<IssueDto>

    @POST("repos/{owner}/{repo}/issues")
    suspend fun createIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateIssueBodyDto
    ): IssueDto

    @PATCH("repos/{owner}/{repo}/issues/{number}")
    suspend fun updateIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("number") number: Int,
        @Body body: UpdateIssueBodyDto
    ): IssueDto

    @GET("repos/{owner}/{repo}/issues/{number}/comments")
    suspend fun getIssueComments(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("number") number: Int
    ): List<IssueCommentDto>

    @POST("repos/{owner}/{repo}/issues/{number}/comments")
    suspend fun addIssueComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("number") number: Int,
        @Body body: CreateCommentBodyDto
    ): IssueCommentDto

    @GET("notifications")
    suspend fun getNotifications(
        @Query("all") all: Boolean = false
    ): List<NotificationDto>

    @PATCH("notifications/threads/{threadId}")
    suspend fun markThreadRead(
        @Path("threadId") threadId: String
    ): Response<Unit>

    @FormUrlEncoded
    @Headers("Accept: application/json")
    @POST
    suspend fun requestDeviceCode(
        @Url url: String = "https://github.com/login/device/code",
        @Field("client_id") clientId: String,
        @Field("scope") scope: String = "repo workflow read:org notifications gist"
    ): DeviceCodeResponseDto

    @FormUrlEncoded
    @Headers("Accept: application/json")
    @POST
    suspend fun pollDeviceToken(
        @Url url: String = "https://github.com/login/oauth/access_token",
        @Field("client_id") clientId: String,
        @Field("device_code") deviceCode: String,
        @Field("grant_type") grantType: String = "urn:ietf:params:oauth:grant-type:device_code"
    ): OAuthTokenResponseDto

    @FormUrlEncoded
    @Headers("Accept: application/json")
    @POST
    suspend fun exchangeOAuthCode(
        @Url url: String = "https://github.com/login/oauth/access_token",
        @Field("client_id") clientId: String,
        @Field("code") code: String,
        @Field("redirect_uri") redirectUri: String,
        @Field("code_verifier") codeVerifier: String
    ): OAuthTokenResponseDto

    // --- Developer Tools, Gists, Watch, Tags, Compare, Secrets, Pages, Dependabot ---

    @GET("repos/{owner}/{repo}/subscription")
    suspend fun checkWatching(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<ResponseBody>

    @PUT("repos/{owner}/{repo}/subscription")
    suspend fun watchRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("subscribed") subscribed: Boolean = true
    ): Response<ResponseBody>

    @DELETE("repos/{owner}/{repo}/subscription")
    suspend fun unwatchRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<Unit>

    @DELETE("repos/{owner}/{repo}/collaborators/{username}")
    suspend fun removeCollaborator(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("username") username: String
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/tags")
    suspend fun getTags(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 30
    ): List<RepoTagDto>

    @GET("repos/{owner}/{repo}/compare/{basehead}")
    suspend fun compareCommits(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("basehead", encoded = true) basehead: String
    ): CompareCommitsResponseDto

    @PATCH("repos/{owner}/{repo}/pulls/{number}")
    suspend fun updatePullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("number") number: Int,
        @Body body: UpdatePullRequestBodyDto
    ): PullRequestDto

    @PATCH("repos/{owner}/{repo}/releases/{releaseId}")
    suspend fun updateRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("releaseId") releaseId: Long,
        @Body body: UpdateReleaseBodyDto
    ): ReleaseDto

    @DELETE("repos/{owner}/{repo}/releases/{releaseId}")
    suspend fun deleteRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("releaseId") releaseId: Long
    ): Response<Unit>

    @POST
    suspend fun uploadReleaseAsset(
        @Url uploadUrl: String,
        @Header("Content-Type") contentType: String,
        @Body body: okhttp3.RequestBody
    ): Response<ResponseBody>

    @GET("repos/{owner}/{repo}/actions/secrets/public-key")
    suspend fun getActionsPublicKey(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): ActionsPublicKeyDto

    @PUT("repos/{owner}/{repo}/actions/secrets/{secretName}")
    suspend fun putActionsSecret(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("secretName") secretName: String,
        @Body body: PutSecretBodyDto
    ): Response<Unit>

    @PUT("repos/{owner}/{repo}/actions/workflows/{workflowId}/enable")
    suspend fun enableWorkflow(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflowId") workflowId: Long
    ): Response<Unit>

    @PUT("repos/{owner}/{repo}/actions/workflows/{workflowId}/disable")
    suspend fun disableWorkflow(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflowId") workflowId: Long
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/dependabot/alerts")
    suspend fun getDependabotAlerts(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 20
    ): List<DependabotAlertDto>

    @GET("repos/{owner}/{repo}/pages")
    suspend fun getGitHubPages(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): GitHubPagesDto

    @GET("gists")
    suspend fun getGists(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 30
    ): List<GistDto>

    @GET("gists/{gistId}")
    suspend fun getGist(
        @Path("gistId") gistId: String
    ): GistDto

    @POST("gists")
    suspend fun createGist(
        @Body body: CreateGistBodyDto
    ): GistDto

    @PATCH("gists/{gistId}")
    suspend fun updateGist(
        @Path("gistId") gistId: String,
        @Body body: UpdateGistBodyDto
    ): GistDto

    @DELETE("gists/{gistId}")
    suspend fun deleteGist(
        @Path("gistId") gistId: String
    ): Response<Unit>

    @GET("search/users")
    suspend fun searchUsers(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 30
    ): SearchUsersResponseDto

    @GET("search/code")
    suspend fun searchCode(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 30
    ): SearchCodeResponseDto
}
