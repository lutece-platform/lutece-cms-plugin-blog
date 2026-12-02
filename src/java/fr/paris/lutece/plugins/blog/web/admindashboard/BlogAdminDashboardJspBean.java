package fr.paris.lutece.plugins.blog.web.admindashboard;

import fr.paris.lutece.plugins.blog.business.Blog;
import fr.paris.lutece.plugins.blog.service.BlogParameterService;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import fr.paris.lutece.portal.util.mvc.admin.MVCAdminJspBean;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.web.dashboard.AdminDashboardJspBean;

/**
 * This class provides the user interface to manage general Blog feature in the site admin dashboard ( modify mandatory tag number )
 */
@RequestScoped
@Named
@Controller( controllerJsp = "ManageAdminDashboard.jsp", controllerPath = "jsp/admin/plugins/blog/", right = "BLOG_ADVANCED_CONFIGURATION" )
public class BlogAdminDashboardJspBean extends MVCAdminJspBean
{
    private static final long serialVersionUID = 3045411044102177294L;
    private static final String UNAUTHORIZED = "Unauthorized";
    @Inject
    private ISecurityTokenService _securityTokenService; 

    public String doModifyBlogAdvancedParameters( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !_securityTokenService.validate( request, AdminDashboardJspBean.TEMPLATE_MANAGE_DASHBOARDS ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        // the permission the screen is shown with: the advanced parameters of the blogs, not those of the users
        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_MANAGE_ADVANCED_PARAMETERS,
                getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }

        BlogParameterService blogParameterService = BlogParameterService.getInstance();
        blogParameterService.updateNumberMandatoryTags(request.getParameter( BlogParameterService.MARK_DEFAULT_NUMBER_MANDATORY_TAGS ) );
        blogParameterService.updateDefaultDateEndPublishing(request.getParameter( BlogParameterService.MARK_DEFAULT_DATE_END_PUBLISHING ) );
        blogParameterService.updateDefaultEditor(request.getParameter( BlogParameterService.MARK_DEFAULT_EDITOR ) );
        blogParameterService.updateUseUploadImagePlugin( request.getParameter( BlogParameterService.MARK_USE_UPLOAD_IMAGE_PLUGIN ) != null );
        blogParameterService.updateUseContentType( request.getParameter( BlogParameterService.MARK_USE_CONTENT_TYPE ) != null );
        blogParameterService.updateAcceptedFileTypes( request.getParameter( BlogParameterService.MARK_ACCEPTED_FILE_TYPES ) );

        return getAdminDashboardsUrl( request, BlogAdminDashboardComponent.ANCHOR_ADMIN_DASHBOARDS );
    }
}
