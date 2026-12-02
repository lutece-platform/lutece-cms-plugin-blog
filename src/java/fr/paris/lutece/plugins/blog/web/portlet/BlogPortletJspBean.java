/*
 * Copyright (c) 2002-2021, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.blog.web.portlet;

import fr.paris.lutece.plugins.blog.business.Blog;
import fr.paris.lutece.plugins.blog.business.BlogHome;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPortlet;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPortletHome;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublication;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublicationHome;
import fr.paris.lutece.plugins.blog.service.BlogParameterService;
import fr.paris.lutece.plugins.blog.service.BlogService;
import fr.paris.lutece.api.user.User;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.business.portlet.PortletType;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.portlet.PortletResourceIdService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.web.constants.Messages;
import org.apache.commons.lang3.math.NumberUtils;
import fr.paris.lutece.portal.web.portlet.PortletJspBean;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.business.user.AdminUser;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;

import java.util.Date;
import java.util.HashMap;
import java.util.List;

/**
 * This class provides the user interface to manage BlogsPortlet features
 */
@RequestScoped
@Named
public class BlogPortletJspBean extends PortletJspBean
{

    private static final long serialVersionUID = 5744334133144418317L;
    public static final String MARK_HTML_CONTENT = "htmlcontent";
    public static final String MARK_EDIT_COMMENT = "editcomment";
    public static final String MARK_WEBAPP_URL = "webapp_url";
    public static final String MARK_LIST_HTMLDOC = "blog_list";
    public static final String MARK_BLOG_ID = "blog_id";

    public static final String PARAMETER_CONTENT_ID = "content_id";
    public static final String PARAMETER_HTML_CONTENT = "html_content";
    public static final String PARAMETER_EDIT_COMMENT = "edit_comment";
    public static final String PARAMETER_PORTLET_NAME = "portlet_name";
    public static final String PARAMETER_HTMLDOC_SELECTED = "blog_selected";

    public static final String TEMPLATE_MODIFY_PORTLET = "admin/portlet/modify_portlet.html";

    /**
     * Returns the BlogPortlet form of creation
     *
     * @param request
     *            The Http rquest
     * @return the html code of the Blog portlet form
     */
    @Override
    public String getCreate( HttpServletRequest request )
    {
        String strPageId = request.getParameter( PARAMETER_PAGE_ID );
        String strPortletTypeId = request.getParameter( PARAMETER_PORTLET_TYPE_ID );
        // the screen needs the permission the creation needs (the pages are checked by init)
        if ( !RBACService.isAuthorized( PortletType.RESOURCE_TYPE, new BlogPortlet( ).getPortletTypeId( ), PortletResourceIdService.PERMISSION_CREATE,
                (User) getUser( ) ) )
        {
            return getAccessDeniedHtml( );
        }
        // only the posts the user may publish are offered
        List<Blog> listBlog = BlogHome.selectByArchiveStatus( false );
        listBlog.removeIf( blog -> !isAuthorizedOnBlog( blog.getId( ), Blog.PERMISSION_PUBLISH ) );
        HashMap<String, Object> model = new HashMap<>( );

        model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
        model.put( MARK_LIST_HTMLDOC, listBlog );

        HtmlTemplate template = getCreateTemplate( strPageId, strPortletTypeId, model );

        return template.getHtml( );
    }

    /**
     * Returns the BlogPortlet form for update
     * 
     * @param request
     *            The Http request
     * @return the html code of the BlogPortlet form
     */
    @Override
    public String getModify( HttpServletRequest request )
    {
        String strPortletId = request.getParameter( PARAMETER_PORTLET_ID );
        int nPortletId = Integer.parseInt( strPortletId );
        BlogPortlet portlet = (BlogPortlet) PortletHome.findByPrimaryKey( nPortletId );
        // the screen needs the permissions the modification needs: on the portlet type and on the post it edits (the pages are checked by init)
        if ( !RBACService.isAuthorized( PortletType.RESOURCE_TYPE, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE,
                (User) getUser( ) ) || !isAuthorizedOnBlog( portlet.getContentId( ), Blog.PERMISSION_MODIFY ) )
        {
            return getAccessDeniedHtml( );
        }
        Blog blog = BlogHome.findByPrimaryKey( portlet.getContentId( ) );
        HashMap<String, Object> model = new HashMap<>( );

        model.put( MARK_HTML_CONTENT, blog.getHtmlContent( ) );
        model.put( MARK_EDIT_COMMENT, blog.getEditComment( ) );
        model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
        model.put( MARK_BLOG_ID, blog.getId( ) );

        HtmlTemplate template = getModifyTemplate( portlet, model );

        return template.getHtml( );
    }

    /**
     * Treats the creation form of a new Blog portlet
     *
     * @param request
     *            The Http request
     * @return The jsp URL which displays the view of the created BlogPortlet portlet
     */
    @Override
    public String doCreate( HttpServletRequest request )
    {
        BlogPortlet portlet = new BlogPortlet( );
        AdminUser user = AdminUserService.getAdminUser( request );
        String strSelectedBlog = request.getParameter( PARAMETER_HTMLDOC_SELECTED );

        // recovers portlet specific attributes
        int nPageId = getPostedPageId( request );
        if ( nPageId < 0 )
        {
            return getInvalidPageIdMessageUrl( request );
        }

        // the permission to create a portlet of this type, on a page in the perimeter of the user
        String strDenied = checkPortletPermission( request, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_CREATE, nPageId );
        if ( strDenied != null )
        {
            return strDenied;
        }

        Blog blog = new Blog( );
        boolean bNewBlog = strSelectedBlog == null || StringUtils.isEmpty( strSelectedBlog ) || !StringUtils.isNumeric( strSelectedBlog );
        // the portlet publishes the post: a new post needs the permissions to create and to publish, an existing one to publish it, not archived
        Blog blogSelected = bNewBlog ? null : BlogHome.findByPrimaryKey( NumberUtils.toInt( strSelectedBlog, -1 ) );
        boolean bAllowed = bNewBlog
                ? isAuthorizedOnBlog( RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_CREATE ) && isAuthorizedOnBlog( RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_PUBLISH )
                : blogSelected != null && !blogSelected.isArchived( ) && isAuthorizedOnBlog( blogSelected.getId( ), Blog.PERMISSION_PUBLISH );
        if ( !bAllowed )
        {
            return AdminMessageService.getMessageUrl( request, Messages.USER_ACCESS_DENIED, AdminMessage.TYPE_STOP );
        }

        if ( bNewBlog )
        {
            blog.setContentLabel( request.getParameter( PARAMETER_PORTLET_NAME ) );
            blog.setVersion( 1 );
            blog.setCreationDate( getSqlDate( ) );
            blog.setUpdateDate( getSqlDate( ) );
            blog.setHtmlContent( request.getParameter( PARAMETER_HTML_CONTENT ) );
            // TODO error validation on edit comment length
            blog.setEditComment( request.getParameter( PARAMETER_EDIT_COMMENT ) );
            blog.setUser( user.getAccessCode( ) );
            blog.setUserCreator( user.getAccessCode( ) );
            BlogHome.addInitialVersion( blog );
        }
        else
        {
            blog = blogSelected;
        }
        int nContentId = blog.getId( );

        // get portlet common attributes
        String strErrorUrl = setPortletCommonData( request, portlet );

        if ( strErrorUrl != null )
        {
            return strErrorUrl;
        }

        portlet.setPageId( nPageId );
        portlet.setContentId( nContentId );
        portlet.setPortletName( request.getParameter( PARAMETER_PORTLET_NAME ) );

        BlogPublication doc = new BlogPublication( );
        doc.setDateEndPublishing(BlogParameterService.getInstance().getDefaultDateEndPublishing());
        portlet.setBlogPublication(doc);

        // Creates the portlet
        BlogPortletHome.getInstance( ).create( portlet );
        blog.setAttachedPortletId( portlet.getId( ) );
        BlogHome.update( blog );
        int nbPublication = BlogPublicationHome.countPublicationByIdBlogAndDate( blog.getId( ), new Date( ) );
        // First publication of this blog -> indexing needed
        if ( nbPublication == 1 )
        {
            BlogService.getInstance( ).fireCreateBlogEvent( blog.getId( ) );
        }

        // Displays the page with the new Portlet
        return getPageUrl( nPageId );
    }

    /**
     * Treats the update form of the BlogPortlet portlet whose identifier is in the http request
     *
     * @param request
     *            The Http request
     * @return The jsp URL which displays the view of the updated portlet
     */
    @Override
    public String doModify( HttpServletRequest request )
    {
        // fetches portlet attributes
        String strPortletId = request.getParameter( PARAMETER_PORTLET_ID );
        int nPortletId = Integer.parseInt( strPortletId );
        BlogPortlet portlet = (BlogPortlet) PortletHome.findByPrimaryKey( nPortletId );

        // the permission to manage a portlet of this type, on its page and on the page posted, and to modify the post it edits
        int nPostedPageId = NumberUtils.toInt( request.getParameter( PARAMETER_PAGE_ID ), portlet.getPageId( ) );
        String strDenied = checkPortletPermission( request, portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE, portlet.getPageId( ),
                nPostedPageId );
        if ( strDenied == null && !isAuthorizedOnBlog( portlet.getContentId( ), Blog.PERMISSION_MODIFY ) )
        {
            strDenied = AdminMessageService.getMessageUrl( request, Messages.USER_ACCESS_DENIED, AdminMessage.TYPE_STOP );
        }
        if ( strDenied != null )
        {
            return strDenied;
        }

        Blog blog = BlogHome.findByPrimaryKey( portlet.getContentId( ) );
        // retrieve portlet common attributes
        String strErrorUrl = setPortletCommonData( request, portlet );

        if ( strErrorUrl != null )
        {
            return strErrorUrl;
        }
        // updates the blog
        blog.setHtmlContent( request.getParameter( PARAMETER_HTML_CONTENT ) );
        blog.setEditComment( request.getParameter( PARAMETER_EDIT_COMMENT ) );
        blog.setUpdateDate( getSqlDate( ) );
        blog.setVersion( blog.getVersion( ) + 1 );
        BlogHome.addNewVersion( blog );

        portlet.setBlogPublication( BlogPublicationHome.findDocPublicationByPimaryKey( nPortletId, portlet.getContentId( ) ) );
        // updates the portlet
        portlet.update( );

        // update of this blog -> re-indexing needed
        BlogService.getInstance( ).fireUpdateBlogEvent( blog.getId( ) );
        // displays the page with the updated portlet
        return getPageUrl( portlet.getPageId( ) );
    }

    /**
     * Tells whether the current user holds a permission on a post
     *
     * @param nIdBlog
     *            the post
     * @param strPermission
     *            the permission
     * @return true if the user holds the permission
     */
    private boolean isAuthorizedOnBlog( int nIdBlog, String strPermission )
    {
        return isAuthorizedOnBlog( String.valueOf( nIdBlog ), strPermission );
    }

    /**
     * Tells whether the current user holds a permission on a post, or on all the posts
     *
     * @param strIdBlog
     *            the post, or the wildcard
     * @param strPermission
     *            the permission
     * @return true if the user holds the permission
     */
    private boolean isAuthorizedOnBlog( String strIdBlog, String strPermission )
    {
        return RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strIdBlog, strPermission, (User) getUser( ) );
    }

    /**
     * The access denied message, in place of a creation or modification screen
     *
     * @return the HTML of the message
     */
    private String getAccessDeniedHtml( )
    {
        return "<div class=\"alert alert-danger\" role=\"alert\">" + I18nService.getLocalizedString( Messages.USER_ACCESS_DENIED, getLocale( ) )
                + "</div>";
    }

    /**
     * Gets the current date in sql format
     *
     * @return the current date in sql format
     */
    protected java.sql.Timestamp getSqlDate( )
    {
        java.util.Date utilDate = new java.util.Date( );
        java.sql.Timestamp sqlDate = new java.sql.Timestamp( utilDate.getTime( ) );

        return ( sqlDate );
    }
}
