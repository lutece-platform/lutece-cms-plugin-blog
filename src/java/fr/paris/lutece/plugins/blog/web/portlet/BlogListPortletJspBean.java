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

import java.sql.Date;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.blog.service.BlogParameterService;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.ArrayUtils;

import fr.paris.lutece.plugins.blog.business.Blog;
import fr.paris.lutece.plugins.blog.business.BlogHome;
import fr.paris.lutece.plugins.blog.business.BlogSearchFilter;
import fr.paris.lutece.plugins.blog.business.BlogSerializable;
import fr.paris.lutece.plugins.blog.business.TagHome;

import fr.paris.lutece.plugins.blog.business.portlet.BlogListPortlet;
import fr.paris.lutece.plugins.blog.business.portlet.BlogListPortletHome;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublication;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublicationHome;
import fr.paris.lutece.plugins.blog.service.BlogService;
import fr.paris.lutece.plugins.blog.service.PublishingService;
import fr.paris.lutece.plugins.blog.service.docsearch.BlogSearchService;
import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.blog.service.BlogAjaxTokenService;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.business.portlet.PortletType;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.portlet.PortletResourceIdService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.util.AppLogService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.util.json.ErrorJsonResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.math.NumberUtils;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.web.portlet.PortletJspBean;
import fr.paris.lutece.portal.web.util.LocalizedPaginator;
import fr.paris.lutece.util.date.DateUtil;
import fr.paris.lutece.util.html.AbstractPaginator;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.json.JsonResponse;
import fr.paris.lutece.util.json.JsonUtil;
import java.util.Map;

/**
 * This class provides the user interface to manage BlogList Portlet
 */
@SessionScoped
@Named
public class BlogListPortletJspBean extends PortletJspBean
{
    // Right
    public static final String RIGHT_MANAGE_ADMIN_SITE = "CORE_ADMIN_SITE";

    public static final String MARK_WEBAPP_URL = "webapp_url";
    public static final String MARK_LIST_HTMLDOC = "blog_list";
    public static final String MARK_LIST_HTMLDOC_PUBLISHED = "blog_list_published";

    public static final String PARAMETER_ACTION_PORTLET_ADD = "add";
    public static final String PARAMETER_ACTION_PORTLET_REMOVE = "remove";
    public static final String PARAMETER_ACTION_PORTLET = "action";

    private static final String PARAMETER_DOCUMENT_ID = "idDocument";
    private static final String PARAMETER_DOCUMENT_ORDER = "orderDocument";
    private static final String PARAMETER_REFRESH_BUTTON = "refresh";
    protected static final String PARAMETER_TAG = "tag_doc";

    protected static final String PARAMETER_SEARCH_TEXT = "search_text";
    protected static final String PARAMETER_UNPUBLISHED = "unpublished";
    protected static final String PARAMETER_DATE_UPDATE_BLOG_AFTER = "dateUpdateBlogAfter";
    protected static final String PARAMETER_DATE_UPDATE_BLOG_BEFOR = "dateUpdateBlogBefor";

    protected static final String PARAMETER_BUTTON_SEARCH = "button_search";
    protected static final String PARAMETER_BUTTON_RESET = "button_reset";

    protected static final String MARK_IS_CHECKED = "is_checked";
    protected static final String MARK_CURRENT_USER = "current_user";
    protected static final String MARK_ID_BLOG = "id";
    protected static final String MARK_SEARCH_TEXT = "search_text";

    protected static final String MARK_PAGINATOR = "paginator";
    protected static final String MARK_NB_ITEMS_PER_PAGE = "nb_items_per_page";
    protected static final String MARK_DATE_UPDATE_BLOG_AFTER = "dateUpdateBlogAfter";
    protected static final String MARK_DATE_UPDATE_BLOG_BEFOR = "dateUpdateBlogBefor";
    protected static final String MARK_UNPUBLISHED = "unpublished";
    protected static final String MARK_LIST_TAG = "list_tag";

    // Properties
    private static final String PROPERTY_DEFAULT_LIST_ITEM_PER_PAGE = "blog.listItems.itemsPerPage";

    private static final String VIEW_MODIFY_PORTLET = "getModify";

    private static final String RESPONSE_SUCCESS = "SUCCESS";
    private static final String RESPONSE_ACCESS_DENIED = "ACCESS_DENIED";

    // //////////////////////////////////////////////////////////////////////////
    // Constants
    private static final long serialVersionUID = 1L;

    // //////////////////////////////////////////////////////////////////////////
    // Class attributes

    private BlogListPortlet _portlet;

    protected String _strCurrentPageIndex;
    protected int _nItemsPerPage;

    protected int _nDefaultItemsPerPage = AppPropertiesService.getPropertyInt( PROPERTY_DEFAULT_LIST_ITEM_PER_PAGE, 20 );

    // Session variable to store working values
    protected boolean _bIsChecked = false;
    protected String _strSearchText;
    protected int _nIsUnpublished = 0;
    protected String _dateUpdateBlogAfter;
    protected String _dateUpdateBlogBefor;
    protected boolean _bIsSorted = false;
    protected String _strSortedAttributeName;
    protected Boolean _bIsAscSort;
    protected String [ ] _strTag;

    /**
     * Returns portlet's properties prefix
     *
     * @return prefix
     */
    public String getPropertiesPrefix( )
    {
        return "portlet.blogdocument";
    }

    /**
     * Return a model that contains the list and paginator infos
     *
     * @param request
     *            The HTTP request
     * @return The map
     */
    protected Map<String, Object> getPaginatedListModel( HttpServletRequest request )
    {
        // only the posts the user may publish are offered
        AdminUser user = AdminUserService.getAdminUser( request );
        List<Integer> listBlogsId = filterBlogIds( request );
        listBlogsId.removeIf( nIdBlog -> !isPublishAllowed( nIdBlog, user ) );

        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nDefaultItemsPerPage, _nItemsPerPage );
        List<Blog> listBlogPublished = new ArrayList<>( );
        List<Blog> listBlogNotPublished = new ArrayList<>( );

        for ( BlogPublication i : _portlet.getArrayBlogs( ) )
        {
            Blog blog = BlogService.getInstance( ).findByPrimaryKeyWithoutBinaries( i.getIdBlog( ) );
            listBlogPublished.add( blog );
            listBlogsId.removeIf( blg -> blg.equals( blog.getId( ) ) );
        }

        LocalizedPaginator<Integer> paginator = new LocalizedPaginator<>( listBlogsId, _nItemsPerPage, getCurrentUrlFromRequest( request ),
                AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex, getLocale( ) );
        List<Blog> listBlog = new ArrayList<>( );

        for ( Integer documentId : paginator.getPageItems( ) )
        {
            Blog blog = BlogService.getInstance( ).findByPrimaryKeyWithoutBinaries( documentId );

            if ( blog != null && !blog.isArchived())
            {
                listBlog.add( blog );
            }
        }

        listBlogNotPublished.addAll( listBlog );

        HashMap<String, Object> model = new HashMap<>( );
        model.put( MARK_PAGINATOR, paginator );
        model.put( MARK_NB_ITEMS_PER_PAGE, "" + _nItemsPerPage );
        model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
        model.put( MARK_LIST_HTMLDOC, listBlogNotPublished );
        model.put( MARK_LIST_HTMLDOC_PUBLISHED, listBlogPublished );

        model.put( MARK_LIST_TAG, TagHome.getTagsReferenceList( ) );
        model.put( MARK_IS_CHECKED, _bIsChecked );
        model.put( MARK_SEARCH_TEXT, _strSearchText );
        model.put( MARK_DATE_UPDATE_BLOG_AFTER, _dateUpdateBlogAfter );
        model.put( MARK_DATE_UPDATE_BLOG_BEFOR, _dateUpdateBlogBefor );
        model.put( MARK_UNPUBLISHED, _nIsUnpublished );
        model.put( BlogAjaxTokenService.MARK_AJAX_TOKEN, BlogAjaxTokenService.getToken( request ) );

        return model;
    }

    /**
     * Get the list of filtered blog ids.
     *
     * @param request
     * @return list of blog id.
     */
    private List<Integer> filterBlogIds( HttpServletRequest request )
    {
        List<Integer> listBlogsId = new ArrayList<>( );
        AdminUser user = AdminUserService.getAdminUser( request );

        if ( StringUtils.isNotBlank( _strSearchText ) || ArrayUtils.isNotEmpty(
                _strTag ) || _bIsChecked || _nIsUnpublished > 0 || _dateUpdateBlogAfter != null || _dateUpdateBlogBefor != null )
        {
            BlogSearchFilter filter = new BlogSearchFilter( );
            if ( StringUtils.isNotBlank( _strSearchText ) )
            {
                filter.setKeywords( _strSearchText );
            }
            if ( ArrayUtils.isNotEmpty( _strTag ) )
            {
                filter.setTag( _strTag );
            }
            if ( _bIsChecked )
            {
                filter.setUser( user.getAccessCode( ) );
            }

            filter.setIsUnpulished( _nIsUnpublished );

            if ( _dateUpdateBlogAfter != null )
            {
                filter.setUpdateDateAfter( DateUtil.formatDate( _dateUpdateBlogAfter, getLocale( ) ) );
            }
            if ( _dateUpdateBlogBefor != null )
            {
                filter.setUpdateDateBefor( DateUtil.formatDate( _dateUpdateBlogBefor, getLocale( ) ) );
            }
            filter.setIsArchived( false );

            BlogSearchService.getInstance( ).getSearchResults( filter, listBlogsId );

        }
        else
        {

            listBlogsId = BlogHome.getIdBlogsList( );
        }

        return listBlogsId;
    }


    /**
     *
     * @param request
     */
    private void setSearchBlog( HttpServletRequest request, String strButtonSearch, String strButtonReset )
    {

        if ( strButtonSearch != null )
        {
            // CURRENT USER
            _bIsChecked = request.getParameter( MARK_CURRENT_USER ) != null;
            _strSearchText = request.getParameter( PARAMETER_SEARCH_TEXT );
            _strTag = request.getParameterValues( PARAMETER_TAG );
            String strUnpublished = request.getParameter(PARAMETER_UNPUBLISHED);

            if (StringUtils.isNotBlank(strUnpublished))
            {
                _nIsUnpublished = Integer.parseInt( strUnpublished );
            }
            else
            {
                _nIsUnpublished = 0;
            }
            _dateUpdateBlogAfter = request.getParameter( PARAMETER_DATE_UPDATE_BLOG_AFTER );
            _dateUpdateBlogBefor = request.getParameter( PARAMETER_DATE_UPDATE_BLOG_BEFOR );

        }
        else
            if ( strButtonReset != null )
            {

                _bIsChecked = false;
                _strSearchText = null;
                _strTag = null;
                _nIsUnpublished = 0;
                _dateUpdateBlogAfter = null;
                _dateUpdateBlogBefor = null;

            }
    }

    public String getSearch( HttpServletRequest request )
    {
        AdminUser user = AdminUserService.getAdminUser( request );
        if ( !isPortletEditionAllowed( user ) )
        {
            return getAjaxRefusal( request, user );
        }
        Map<String, Object> data = new HashMap<>( );
        String strButtonSearch = request.getParameter( PARAMETER_BUTTON_SEARCH );
        String strButtonReset = request.getParameter( PARAMETER_BUTTON_RESET );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, _nDefaultItemsPerPage);
        setSearchBlog( request, strButtonSearch, strButtonReset );

        List<Integer> listBlogsId = filterBlogIds( request );
        // only the posts the user may publish are offered
        listBlogsId.removeIf( nIdBlog -> !isPublishAllowed( nIdBlog, user ) );

        List<BlogSerializable> listBlogNotPublished = new ArrayList<>( );

        for ( BlogPublication i : _portlet.getArrayBlogs( ) )
        {
            Blog blog = BlogService.getInstance( ).findByPrimaryKeyWithoutBinaries( i.getIdBlog( ) );
            listBlogsId.removeIf( blg -> blg.equals( blog.getId( ) ) );
        }
        LocalizedPaginator<Integer> paginator = new LocalizedPaginator<>( listBlogsId, _nItemsPerPage, getCurrentUrlFromRequest( request ),
                AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex, getLocale( ) );

        for ( Integer nBlogId : paginator.getPageItems( ) )
        {
            Blog blog = BlogService.getInstance( ).findByPrimaryKeyWithoutBinaries( nBlogId );
            if ( blog != null )
            {
                listBlogNotPublished.add( new BlogSerializable( blog.getId( ), blog.getContentLabel( ) ) );
            }
        }
        data.put( MARK_LIST_HTMLDOC, listBlogNotPublished );
        JsonResponse json = new JsonResponse( data );
        return JsonUtil.buildJsonResponse( json );
    }

    /**
     * Returns the Download portlet creation form
     *
     * @param request
     *            The http request
     * @return The HTML form
     */
    @Override
    public String getCreate( HttpServletRequest request )
    {
        String strIdPage = request.getParameter( PARAMETER_PAGE_ID );
        String strIdPortletType = request.getParameter( PARAMETER_PORTLET_TYPE_ID );
        // the screen needs the permission the creation needs (the pages are checked by init)
        if ( !isAuthorizedOnPortletType( new BlogListPortlet( ).getPortletTypeId( ), PortletResourceIdService.PERMISSION_CREATE ) )
        {
            return getAccessDeniedHtml( );
        }
        _portlet = ( _portlet != null && _portlet.getId( ) == 0 && request.getParameter( AbstractPaginator.PARAMETER_PAGE_INDEX ) != null ) ? _portlet
                : new BlogListPortlet( );
        Map<String, Object> model = getPaginatedListModel( request );
        HtmlTemplate template = getCreateTemplate( strIdPage, strIdPortletType, model );

        return template.getHtml( );
    }

    /**
     * Returns the Download portlet modification form
     *
     * @param request
     *            The Http request
     * @return The HTML form
     */
    @View( VIEW_MODIFY_PORTLET )
    @Override
    public String getModify( HttpServletRequest request )
    {
        String strPortletId = request.getParameter( PARAMETER_PORTLET_ID );
        int nPortletId = Integer.parseInt( strPortletId );
        // the screen needs the permission the modification needs (the pages are checked by init)
        if ( !isAuthorizedOnPortletType( new BlogListPortlet( ).getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE ) )
        {
            return getAccessDeniedHtml( );
        }
        _portlet = ( _portlet != null && _portlet.getId( ) == nPortletId && request.getParameter( AbstractPaginator.PARAMETER_PAGE_INDEX ) != null ) ? _portlet
                : (BlogListPortlet) PortletHome.findByPrimaryKey( nPortletId );
        Map<String, Object> model = getPaginatedListModel( request );

        HtmlTemplate template = getModifyTemplate( _portlet, model );

        return template.getHtml( );
    }

    /**
     * Process portlet's creation
     *
     * @param request
     *            The Http request
     * @return The Jsp management URL of the process result
     */
    @Override
    public String doCreate( HttpServletRequest request )
    {

        String button = request.getParameter( PARAMETER_REFRESH_BUTTON );
        _nDefaultItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, _nDefaultItemsPerPage );
        String strIdPage = request.getParameter( PARAMETER_PAGE_ID );
        String strButtonSearch = request.getParameter( PARAMETER_BUTTON_SEARCH );
        String strButtonReset = request.getParameter( PARAMETER_BUTTON_RESET );
        int nIdPage = Integer.parseInt( strIdPage );

        if ( ( button != null && button.equals( PARAMETER_REFRESH_BUTTON ) ) || strButtonSearch != null || strButtonReset != null )
        {

            setSearchBlog( request, strButtonSearch, strButtonReset );
            return "../../DoCreatePortlet.jsp?portlet_type_id=" + BlogListPortlet.RESOURCE_ID + "&page_id=" + strIdPage + "&"
                    + AbstractPaginator.PARAMETER_PAGE_INDEX + "=1";
        }

        int order = 1;

        // the permission to create a portlet of this type, on a page in the perimeter of the user, and to publish the posts added
        String strErrorUrl = checkPortletPermission( request, _portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_CREATE, nIdPage );
        if ( strErrorUrl == null )
        {
            strErrorUrl = checkPublishedBlogs( request, 0 );
        }
        if ( strErrorUrl != null )
        {
            return strErrorUrl;
        }

        // get portlet common attributes
        strErrorUrl = setPortletCommonData( request, _portlet );

        if ( strErrorUrl != null )
        {
            return strErrorUrl;
        }

        _portlet.setPageId( nIdPage );

        for ( BlogPublication doc : _portlet.getArrayBlogs( ) )
        {

            doc.setBlogOrder( order );
            order++;

        }
        // Portlet creation
        BlogListPortletHome.getInstance( ).create( _portlet );

        for ( BlogPublication doc : _portlet.getArrayBlogs( ) )
        {
            int nbPublication = BlogPublicationHome.countPublicationByIdBlogAndDate( doc.getIdBlog( ), new java.util.Date( ) );
            // First publication of this blog -> indexing needed
            if ( nbPublication == 1 )
            {
                BlogService.getInstance( ).fireCreateBlogEvent( doc.getIdBlog( ) );
            }
        }

        // Displays the page with the new Portlet
        return getPageUrl( nIdPage );
    }

    /**
     * Process portlet's modification
     *
     * @param request
     *            The http request
     * @return Management's Url
     */
    @Override
    public String doModify( HttpServletRequest request )
    {

        _nDefaultItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, _nDefaultItemsPerPage );
        String button = request.getParameter( PARAMETER_REFRESH_BUTTON );
        String strButtonSearch = request.getParameter( PARAMETER_BUTTON_SEARCH );
        String strButtonReset = request.getParameter( PARAMETER_BUTTON_RESET );

        if ( ( button != null && button.equals( PARAMETER_REFRESH_BUTTON ) ) || strButtonSearch != null || strButtonReset != null )
        {

            setSearchBlog( request, strButtonSearch, strButtonReset );
            return "../../DoModifyPortlet.jsp?portlet_id=" + _portlet.getId( ) + "&" + AbstractPaginator.PARAMETER_PAGE_INDEX + "=1";
        }

        int order = 1;

        // the permission to manage a portlet of this type, on its page and on the page posted, and to publish or unpublish the posts changed
        int nPostedPageId = NumberUtils.toInt( request.getParameter( PARAMETER_PAGE_ID ), _portlet.getPageId( ) );
        String strErrorUrl = checkPortletPermission( request, _portlet.getPortletTypeId( ), PortletResourceIdService.PERMISSION_MANAGE,
                _portlet.getPageId( ), nPostedPageId );
        if ( strErrorUrl == null )
        {
            strErrorUrl = checkPublishedBlogs( request, _portlet.getId( ) );
        }
        if ( strErrorUrl != null )
        {
            return strErrorUrl;
        }

        // retrieve portlet common attributes
        strErrorUrl = setPortletCommonData( request, _portlet );

        if ( strErrorUrl != null )
        {
            return strErrorUrl;
        }

        for ( BlogPublication doc : _portlet.getArrayBlogs( ) )
        {

            doc.setBlogOrder( order );
            order++;

        }
        // updates the portlet
        _portlet.update( );

        for ( Integer removedBlog : _portlet.getRemovedBlogsId( ) )
        {
            int nbPublication = BlogPublicationHome.countPublicationByIdBlogAndDate( removedBlog, new java.util.Date( ) );
            // Last publication of this blog removed -> removing from index
            if ( nbPublication == 0 )
            {
                BlogService.getInstance( ).fireDeleteBlogEvent( removedBlog );
            }
        }

        for ( BlogPublication doc : _portlet.getArrayBlogs( ) )
        {
            int nbPublication = BlogPublicationHome.countPublicationByIdBlogAndDate( doc.getIdBlog( ), new java.util.Date( ) );
            // First publication of this blog -> indexing needed
            if ( nbPublication == 1 )
            {
                BlogService.getInstance( ).fireCreateBlogEvent( doc.getIdBlog( ) );
            }
        }

        // displays the page withe the potlet updated
        return getPageUrl( _portlet.getPageId( ) );
    }

    /**
     * Update blog portlet
     *
     * @param request
     * @return Json The Json succes or echec
     * @throws ParseException
     */
    public String updatePortletDocument( HttpServletRequest request ) throws ParseException
    {
        // recovers portlet attributes

        String strAction = request.getParameter( PARAMETER_ACTION_PORTLET );
        String strIdDocument = request.getParameter( PARAMETER_DOCUMENT_ID );
        String strOrderDocument = request.getParameter( PARAMETER_DOCUMENT_ORDER );

        int nIdDocument = NumberUtils.toInt( strIdDocument, -1 );

        // a change of the list kept in session: sent by POST with the token, by a user who may edit the portlet and publish the post
        AdminUser user = AdminUserService.getAdminUser( request );
        if ( !isPortletEditionAllowed( user ) || !BlogAjaxTokenService.isValid( request ) || !isPublishAllowed( nIdDocument, user ) )
        {
            return getAjaxRefusal( request, user );
        }
        BlogPublication doc = PublishingService.getInstance( ).getBlogPublication( _portlet.getId( ), nIdDocument );
        if ( doc == null )
        {
            doc = new BlogPublication( );
            doc.setDateEndPublishing(BlogParameterService.getInstance().getDefaultDateEndPublishing());
            doc.setIdBlog( nIdDocument );
        }
        if ( strAction != null && !strAction.isEmpty( ) && strAction.equals( PARAMETER_ACTION_PORTLET_ADD ) )
        {

            int nDocumentOrder = Integer.parseInt( strOrderDocument );
            _portlet.addIdBlogs( nDocumentOrder, doc );

        }
        else
            if ( strAction != null && !strAction.isEmpty( ) && strAction.equals( PARAMETER_ACTION_PORTLET_REMOVE ) )
            {

                _portlet.removeBlogs( doc );

            }

        return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_SUCCESS ) );
    }

    /**
     * Tells whether the user may edit the portlet kept in session: the right of the site, the permission on the portlet type (creation of a
     * new portlet, management of an existing one) and its page in the perimeter of the user
     *
     * @param user
     *            the user
     * @return true if the user may edit the portlet
     */
    private boolean isPortletEditionAllowed( AdminUser user )
    {
        if ( user == null || _portlet == null || !user.checkRight( RIGHT_MANAGE_ADMIN_SITE ) )
        {
            return false;
        }
        String strPermission = ( _portlet.getId( ) == 0 ) ? PortletResourceIdService.PERMISSION_CREATE : PortletResourceIdService.PERMISSION_MANAGE;
        return RBACService.isAuthorized( PortletType.RESOURCE_TYPE, _portlet.getPortletTypeId( ), strPermission, (User) user )
                && ( _portlet.getId( ) == 0 || isPageInPerimeter( _portlet.getPageId( ), user ) );
    }

    /**
     * Tells whether the user may publish a post in the portlet, or remove it from the portlet: an existing post he holds the permission to
     * publish
     *
     * @param nIdBlog
     *            the post
     * @param user
     *            the user
     * @return true if the user may publish the post
     */
    private static boolean isPublishAllowed( int nIdBlog, AdminUser user )
    {
        return nIdBlog > 0 && user != null && BlogHome.findByPrimaryKey( nIdBlog ) != null
                && RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, String.valueOf( nIdBlog ), Blog.PERMISSION_PUBLISH, (User) user );
    }

    /**
     * Checks the posts the saved portlet adds or removes: the user must hold the permission to publish each of them, and a post added must not
     * be archived
     *
     * @param request
     *            the request
     * @param nIdPortlet
     *            the portlet saved, 0 for a creation
     * @return the URL of the access denied message, or null if allowed
     */
    private String checkPublishedBlogs( HttpServletRequest request, int nIdPortlet )
    {
        AdminUser user = AdminUserService.getAdminUser( request );
        java.util.Set<Integer> setBefore = new java.util.HashSet<>( );
        if ( nIdPortlet > 0 )
        {
            BlogPublicationHome.getDocPublicationByPortlet( nIdPortlet ).forEach( pub -> setBefore.add( pub.getIdBlog( ) ) );
        }
        java.util.Set<Integer> setAfter = new java.util.HashSet<>( );
        _portlet.getArrayBlogs( ).forEach( pub -> setAfter.add( pub.getIdBlog( ) ) );

        for ( Integer nIdBlog : setAfter )
        {
            if ( !setBefore.contains( nIdBlog ) )
            {
                Blog blog = BlogHome.findByPrimaryKey( nIdBlog );
                if ( blog == null || blog.isArchived( ) || !isPublishAllowed( nIdBlog, user ) )
                {
                    return getAccessDeniedUrl( request, user, nIdBlog );
                }
            }
        }
        for ( Integer nIdBlog : setBefore )
        {
            if ( !setAfter.contains( nIdBlog ) && BlogHome.findByPrimaryKey( nIdBlog ) != null && !isPublishAllowed( nIdBlog, user ) )
            {
                return getAccessDeniedUrl( request, user, nIdBlog );
            }
        }
        return null;
    }

    /**
     * The access denied message of a post the user may not publish
     *
     * @param request
     *            the request
     * @param user
     *            the user
     * @param nIdBlog
     *            the post
     * @return the URL of the message
     */
    private static String getAccessDeniedUrl( HttpServletRequest request, AdminUser user, int nIdBlog )
    {
        AppLogService.info( "Blog list portlet: user {} may not publish or unpublish the post {}", ( user != null ) ? user.getAccessCode( ) : null, nIdBlog );
        return AdminMessageService.getMessageUrl( request, Messages.USER_ACCESS_DENIED, AdminMessage.TYPE_STOP );
    }

    /**
     * The JSON of a refused AJAX request, with the status 403
     *
     * @param request
     *            the request
     * @param user
     *            the user
     * @return the JSON of the refusal
     */
    private static String getAjaxRefusal( HttpServletRequest request, AdminUser user )
    {
        AppLogService.info( "Blog list portlet AJAX request refused: user {}, {} {}", ( user != null ) ? user.getAccessCode( ) : null, request.getMethod( ),
                request.getRequestURI( ) );
        HttpServletResponse response = LocalVariables.getResponse( );
        if ( response != null )
        {
            response.setStatus( HttpServletResponse.SC_FORBIDDEN );
        }
        return JsonUtil.buildJsonResponse( new ErrorJsonResponse( RESPONSE_ACCESS_DENIED ) );
    }

    /**
     * Tells whether the current user holds a permission on a portlet type
     *
     * @param strPortletTypeId
     *            the portlet type
     * @param strPermission
     *            the permission on the portlet type
     * @return true if the user holds the permission
     */
    private boolean isAuthorizedOnPortletType( String strPortletTypeId, String strPermission )
    {
        return RBACService.isAuthorized( PortletType.RESOURCE_TYPE, strPortletTypeId, strPermission, (User) getUser( ) );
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
     *
     * @param request
     * @return
     */
    public static String getCurrentUrlFromRequest( HttpServletRequest request )
    {
        StringBuffer sbRequestURL = request.getRequestURL( );
        String queryString = request.getQueryString( );

        if ( queryString == null )
        {

            return sbRequestURL.toString( );

        }
        else
            if ( request.getParameter( AbstractPaginator.PARAMETER_PAGE_INDEX ) != null )
            {

                String [ ] query = queryString.split( "&" + AbstractPaginator.PARAMETER_PAGE_INDEX );
                queryString = query [0];
            }

        return sbRequestURL.append( '?' ).append( queryString ).toString( );
    }

}
